import assert from "node:assert/strict";
import crypto from "node:crypto";
import test from "node:test";
import { createApp } from "../src/app.js";
import { AuthError, createAuthService } from "../src/authService.js";
import { normalizeDatabaseUrl } from "../src/db.js";
import { hashPassword, hashToken, signJwt, verifyJwt, verifyPassword } from "../src/security.js";

function createInMemoryPool() {
  const users = [];
  const sessions = [];

  const queryHandler = async (sql, params = []) => {
    const normalized = sql.replace(/\s+/g, " ").trim();

    if (normalized === "BEGIN" || normalized === "COMMIT" || normalized === "ROLLBACK") {
      return { rows: [] };
    }

    if (normalized.startsWith("SELECT username_lower, email_lower FROM users")) {
      const [usernameLower, emailLower] = params;
      const found = users.filter(
        (u) => u.username_lower === usernameLower || u.email_lower === emailLower,
      );
      return { rows: found };
    }

    if (normalized.startsWith("INSERT INTO users")) {
      const [username, usernameLower, email, emailLower, passwordHash] = params;
      const row = {
        id: crypto.randomUUID(),
        username,
        username_lower: usernameLower,
        email,
        email_lower: emailLower,
        password_hash: passwordHash,
        rating: 1200,
        created_at: new Date(),
      };
      users.push(row);
      return { rows: [row] };
    }

    if (normalized.startsWith("INSERT INTO auth_sessions")) {
      const [id, userId, tokenHash, expiresAt] = params;
      sessions.push({
        id,
        user_id: userId,
        token_hash: tokenHash,
        expires_at: expiresAt,
        created_at: new Date(),
        revoked_at: null,
      });
      return { rows: [] };
    }

    if (normalized.startsWith("SELECT id, username, email, password_hash, rating, created_at FROM users")) {
      const [identifierLower] = params;
      const found = users.filter(
        (u) => u.email_lower === identifierLower || u.username_lower === identifierLower,
      );
      return { rows: found };
    }

    if (normalized.startsWith("SELECT u.id, u.username, u.email, u.rating, u.created_at FROM auth_sessions")) {
      const [sid, sub, tokenHash] = params;
      const session = sessions.find(
        (s) =>
          s.id === sid &&
          s.user_id === sub &&
          s.token_hash === tokenHash &&
          s.revoked_at === null &&
          s.expires_at > new Date(),
      );
      if (!session) return { rows: [] };
      const user = users.find((u) => u.id === session.user_id);
      return { rows: user ? [user] : [] };
    }

    if (normalized.startsWith("UPDATE auth_sessions SET revoked_at = NOW() WHERE id = $1")) {
      const [sid, tokenHash] = params;
      const session = sessions.find((s) => s.id === sid && s.token_hash === tokenHash && s.revoked_at === null);
      if (session) session.revoked_at = new Date();
      return { rows: [] };
    }

    if (normalized.startsWith("UPDATE auth_sessions SET revoked_at = NOW() WHERE user_id = $1 AND id <> $2")) {
      const [userId, keepSid] = params;
      for (const s of sessions) {
        if (s.user_id === userId && s.id !== keepSid && s.revoked_at === null) {
          s.revoked_at = new Date();
        }
      }
      return { rows: [] };
    }

    if (normalized.startsWith("UPDATE auth_sessions SET revoked_at = NOW() WHERE user_id = $1")) {
      const [userId] = params;
      for (const s of sessions) {
        if (s.user_id === userId && s.revoked_at === null) {
          s.revoked_at = new Date();
        }
      }
      return { rows: [] };
    }

    if (normalized.startsWith("SELECT password_hash FROM users WHERE id = $1")) {
      const [userId] = params;
      const user = users.find((u) => u.id === userId);
      return { rows: user ? [{ password_hash: user.password_hash }] : [] };
    }

    if (normalized.startsWith("UPDATE users SET password_hash = $1")) {
      const [passwordHash, userId] = params;
      const user = users.find((u) => u.id === userId);
      if (user) user.password_hash = passwordHash;
      return { rows: [] };
    }

    throw new Error(`Unhandled SQL in test stub: ${normalized}`);
  };

  return {
    query: queryHandler,
    connect: async () => ({
      query: queryHandler,
      release: () => {},
    }),
  };
}

test("password hashing and verification roundtrip", async () => {
  const hash = await hashPassword("Chess2026");
  assert.ok(hash.startsWith("scrypt$"));
  assert.equal(await verifyPassword("Chess2026", hash), true);
  assert.equal(await verifyPassword("WrongPass1", hash), false);
});

test("JWT signing and verification rejects tampering and expiration", () => {
  const secret = "test-secret-with-at-least-32-characters-long";
  const token = signJwt({ sub: "u1", sid: "s1" }, secret, 60);
  const claims = verifyJwt(token, secret);
  assert.equal(claims.sub, "u1");
  assert.equal(verifyJwt(`${token}tamper`, secret), null);

  const expired = signJwt({ sub: "u1" }, secret, -10);
  assert.equal(verifyJwt(expired, secret), null);
  assert.equal(hashToken(token).length, 64);
});

test("authService registers, detects duplicates, logs in, verifies /me, and revokes on logout", async () => {
  const pool = createInMemoryPool();
  const authService = createAuthService({
    pool,
    jwtSecret: "test-secret-with-at-least-32-characters-long",
  });

  const reg = await authService.register({
    username: "GrandMaster_UZ",
    email: "gm@chessman.app",
    password: "Chess2026",
  });
  assert.equal(reg.user.username, "GrandMaster_UZ");
  assert.equal(reg.user.email, "gm@chessman.app");
  assert.equal(reg.user.rating, 1200);
  assert.ok(reg.token);

  await assert.rejects(
    () =>
      authService.register({
        username: "grandmaster_uz",
        email: "other@chessman.app",
        password: "Chess2026",
      }),
    (err) => err instanceof AuthError && err.code === "USERNAME_TAKEN" && err.statusCode === 409,
  );

  await assert.rejects(
    () =>
      authService.register({
        username: "other_user",
        email: "GM@CHESSMAN.APP",
        password: "Chess2026",
      }),
    (err) => err instanceof AuthError && err.code === "EMAIL_TAKEN" && err.statusCode === 409,
  );

  const loginByUsername = await authService.login({
    identifier: "grandmaster_uz",
    password: "Chess2026",
  });
  assert.equal(loginByUsername.user.id, reg.user.id);

  const loginByEmail = await authService.login({
    identifier: "GM@chessman.app",
    password: "Chess2026",
  });
  assert.equal(loginByEmail.user.id, reg.user.id);

  await assert.rejects(
    () => authService.login({ identifier: "gm@chessman.app", password: "WrongPassword1" }),
    (err) => err instanceof AuthError && err.code === "INVALID_CREDENTIALS" && err.statusCode === 401,
  );

  const me = await authService.getCurrentUser(loginByEmail.token);
  assert.equal(me.user.username, "GrandMaster_UZ");

  await authService.logout(loginByEmail.token);
  await assert.rejects(
    () => authService.getCurrentUser(loginByEmail.token),
    (err) => err instanceof AuthError && err.code === "UNAUTHORIZED" && err.statusCode === 401,
  );
});

test("HTTP app serves /health, /api/auth/register, /api/auth/login, /api/auth/me", async () => {
  const pool = createInMemoryPool();
  const authService = createAuthService({
    pool,
    jwtSecret: "test-secret-with-at-least-32-characters-long",
  });
  const server = createApp({
    authService,
    checkDbHealth: async () => {},
  });

  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    const healthRes = await fetch(`${baseUrl}/health`);
    assert.equal(healthRes.status, 200);
    assert.deepEqual(await healthRes.json(), { ok: true, database: "connected" });

    const regRes = await fetch(`${baseUrl}/api/auth/register`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        username: "player_one",
        email: "one@chessman.app",
        password: "Password1",
      }),
    });
    assert.equal(regRes.status, 201);
    const regBody = await regRes.json();
    assert.equal(regBody.user.username, "player_one");

    const meRes = await fetch(`${baseUrl}/api/auth/me`, {
      headers: { Authorization: `Bearer ${regBody.token}` },
    });
    assert.equal(meRes.status, 200);
    const meBody = await meRes.json();
    assert.equal(meBody.user.email, "one@chessman.app");

    const secondLoginRes = await fetch(`${baseUrl}/api/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        identifier: "player_one",
        password: "Password1",
      }),
    });
    assert.equal(secondLoginRes.status, 200);
    const secondLoginBody = await secondLoginRes.json();

    const changePassRes = await fetch(`${baseUrl}/api/auth/change-password`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${secondLoginBody.token}`,
      },
      body: JSON.stringify({
        currentPassword: "Password1",
        newPassword: "NewPassword2",
      }),
    });
    assert.equal(changePassRes.status, 200);

    // Earlier session was revoked when password changed; current session remains active.
    const oldMeRes = await fetch(`${baseUrl}/api/auth/me`, {
      headers: { Authorization: `Bearer ${regBody.token}` },
    });
    assert.equal(oldMeRes.status, 401);

    const activeMeRes = await fetch(`${baseUrl}/api/auth/me`, {
      headers: { Authorization: `Bearer ${secondLoginBody.token}` },
    });
    assert.equal(activeMeRes.status, 200);

    // logout-all revokes the remaining active session.
    const logoutAllRes = await fetch(`${baseUrl}/api/auth/logout-all`, {
      method: "POST",
      headers: { Authorization: `Bearer ${secondLoginBody.token}` },
    });
    assert.equal(logoutAllRes.status, 200);

    const afterLogoutAllMe = await fetch(`${baseUrl}/api/auth/me`, {
      headers: { Authorization: `Bearer ${secondLoginBody.token}` },
    });
    assert.equal(afterLogoutAllMe.status, 401);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test("normalizeDatabaseUrl upgrades sslmode=require to verify-full", () => {
  const input = "postgresql://user:pass@ep-test.aws.neon.tech/neondb?sslmode=require&channel_binding=require";
  const output = normalizeDatabaseUrl(input);
  assert.ok(output.includes("sslmode=verify-full"));
  assert.ok(output.includes("channel_binding=require"));
});

test("rate limiter enforces 429 on excessive login attempts", async () => {
  const pool = createInMemoryPool();
  const authService = createAuthService({
    pool,
    jwtSecret: "test-secret-with-at-least-32-characters-long",
  });
  const server = createApp({
    authService,
    checkDbHealth: async () => {},
    rateLimitMax: 2,
  });

  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    for (let i = 0; i < 2; i += 1) {
      const res = await fetch(`${baseUrl}/api/auth/login`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ identifier: "nobody", password: "Password1" }),
      });
      assert.equal(res.status, 401);
    }

    const limitedRes = await fetch(`${baseUrl}/api/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ identifier: "nobody", password: "Password1" }),
    });
    assert.equal(limitedRes.status, 429);
    const body = await limitedRes.json();
    assert.equal(body.error, "RATE_LIMITED");
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});
