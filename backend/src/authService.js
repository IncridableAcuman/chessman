import crypto from "node:crypto";
import { hashPassword, hashToken, signJwt, verifyJwt, verifyPassword } from "./security.js";
import {
  validateChangePasswordInput,
  validateLoginInput,
  validateRegistrationInput,
} from "./validation.js";

export class AuthError extends Error {
  constructor(statusCode, code, message) {
    super(message);
    this.statusCode = statusCode;
    this.code = code;
  }
}

function toUserDto(row) {
  return {
    id: row.id,
    username: row.username,
    email: row.email,
    rating: row.rating,
    createdAt: row.created_at instanceof Date ? row.created_at.toISOString() : String(row.created_at),
  };
}

export function createAuthService({ pool, jwtSecret, sessionTtlSeconds = 60 * 60 * 24 * 30 }) {
  async function createSessionForUser(client, userRow) {
    const sessionId = crypto.randomUUID();
    const token = signJwt(
      {
        sub: userRow.id,
        sid: sessionId,
        username: userRow.username,
      },
      jwtSecret,
      sessionTtlSeconds,
    );
    const expiresAt = new Date(Date.now() + sessionTtlSeconds * 1000);
    await client.query(
      `INSERT INTO auth_sessions (id, user_id, token_hash, expires_at)
       VALUES ($1, $2, $3, $4)`,
      [sessionId, userRow.id, hashToken(token), expiresAt],
    );
    return {
      token,
      user: toUserDto(userRow),
    };
  }

  return {
    async register(input) {
      const validated = validateRegistrationInput(input ?? {});
      if (!validated.ok) {
        throw new AuthError(400, validated.code, validated.message);
      }

      const usernameLower = validated.username.toLowerCase();
      const emailLower = validated.email.toLowerCase();
      const passwordHash = await hashPassword(validated.password);

      const client = await pool.connect();
      try {
        await client.query("BEGIN");

        const existing = await client.query(
          `SELECT username_lower, email_lower
           FROM users
           WHERE username_lower = $1 OR email_lower = $2
           LIMIT 1`,
          [usernameLower, emailLower],
        );

        if (existing.rows.length > 0) {
          const row = existing.rows[0];
          if (row.email_lower === emailLower) {
            throw new AuthError(409, "EMAIL_TAKEN", "An account with this email already exists.");
          }
          throw new AuthError(409, "USERNAME_TAKEN", "This username is already taken.");
        }

        const inserted = await client.query(
          `INSERT INTO users (username, username_lower, email, email_lower, password_hash)
           VALUES ($1, $2, $3, $4, $5)
           RETURNING id, username, email, rating, created_at`,
          [validated.username, usernameLower, validated.email, emailLower, passwordHash],
        );

        const sessionResult = await createSessionForUser(client, inserted.rows[0]);
        await client.query("COMMIT");
        return sessionResult;
      } catch (err) {
        await client.query("ROLLBACK").catch(() => {});
        if (err instanceof AuthError) throw err;
        if (err?.code === "23505") {
          const detail = String(err.detail ?? "").toLowerCase();
          if (detail.includes("email")) {
            throw new AuthError(409, "EMAIL_TAKEN", "An account with this email already exists.");
          }
          throw new AuthError(409, "USERNAME_TAKEN", "This username is already taken.");
        }
        throw err;
      } finally {
        client.release();
      }
    },

    async login(input) {
      const validated = validateLoginInput(input ?? {});
      if (!validated.ok) {
        throw new AuthError(400, validated.code, validated.message);
      }

      const identifierLower = validated.identifier.toLowerCase();
      const userQuery = await pool.query(
        `SELECT id, username, email, password_hash, rating, created_at
         FROM users
         WHERE email_lower = $1 OR username_lower = $1
         LIMIT 1`,
        [identifierLower],
      );

      if (userQuery.rows.length === 0) {
        throw new AuthError(401, "INVALID_CREDENTIALS", "Invalid email/username or password.");
      }

      const userRow = userQuery.rows[0];
      const passwordOk = await verifyPassword(validated.password, userRow.password_hash);
      if (!passwordOk) {
        throw new AuthError(401, "INVALID_CREDENTIALS", "Invalid email/username or password.");
      }

      const client = await pool.connect();
      try {
        await client.query("BEGIN");
        const sessionResult = await createSessionForUser(client, userRow);
        await client.query("COMMIT");
        return sessionResult;
      } catch (err) {
        await client.query("ROLLBACK").catch(() => {});
        throw err;
      } finally {
        client.release();
      }
    },

    async getCurrentUser(token) {
      const claims = verifyJwt(token, jwtSecret);
      if (!claims || typeof claims.sid !== "string" || typeof claims.sub !== "string") {
        throw new AuthError(401, "UNAUTHORIZED", "Authentication token is invalid or expired.");
      }

      const result = await pool.query(
        `SELECT u.id, u.username, u.email, u.rating, u.created_at
         FROM auth_sessions s
         INNER JOIN users u ON u.id = s.user_id
         WHERE s.id = $1
           AND s.user_id = $2
           AND s.token_hash = $3
           AND s.revoked_at IS NULL
           AND s.expires_at > NOW()
         LIMIT 1`,
        [claims.sid, claims.sub, hashToken(token)],
      );

      if (result.rows.length === 0) {
        throw new AuthError(401, "UNAUTHORIZED", "Session is invalid or has been revoked.");
      }

      return { user: toUserDto(result.rows[0]) };
    },

    async logout(token) {
      const claims = verifyJwt(token, jwtSecret);
      if (!claims || typeof claims.sid !== "string") {
        return { ok: true };
      }

      await pool.query(
        `UPDATE auth_sessions
         SET revoked_at = NOW()
         WHERE id = $1 AND token_hash = $2 AND revoked_at IS NULL`,
        [claims.sid, hashToken(token)],
      );
      return { ok: true };
    },

    async logoutAll(token) {
      const { user } = await this.getCurrentUser(token);
      await pool.query(
        `UPDATE auth_sessions
         SET revoked_at = NOW()
         WHERE user_id = $1 AND revoked_at IS NULL`,
        [user.id],
      );
      return { ok: true };
    },

    async changePassword(token, input) {
      const { user } = await this.getCurrentUser(token);
      const claims = verifyJwt(token, jwtSecret);
      const validated = validateChangePasswordInput(input ?? {});
      if (!validated.ok) {
        throw new AuthError(400, validated.code, validated.message);
      }

      const userQuery = await pool.query(
        `SELECT password_hash
         FROM users
         WHERE id = $1
         LIMIT 1`,
        [user.id],
      );
      if (userQuery.rows.length === 0) {
        throw new AuthError(401, "UNAUTHORIZED", "Account no longer exists.");
      }

      const currentOk = await verifyPassword(
        validated.currentPassword,
        userQuery.rows[0].password_hash,
      );
      if (!currentOk) {
        throw new AuthError(401, "INVALID_CREDENTIALS", "Current password is incorrect.");
      }

      const newPasswordHash = await hashPassword(validated.newPassword);
      const client = await pool.connect();
      try {
        await client.query("BEGIN");
        await client.query(
          `UPDATE users
           SET password_hash = $1, updated_at = NOW()
           WHERE id = $2`,
          [newPasswordHash, user.id],
        );
        await client.query(
          `UPDATE auth_sessions
           SET revoked_at = NOW()
           WHERE user_id = $1 AND id <> $2 AND revoked_at IS NULL`,
          [user.id, claims.sid],
        );
        await client.query("COMMIT");
      } catch (err) {
        await client.query("ROLLBACK").catch(() => {});
        throw err;
      } finally {
        client.release();
      }

      return { ok: true };
    },
  };
}
