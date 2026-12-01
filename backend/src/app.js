import http from "node:http";
import { AuthError } from "./authService.js";

const MAX_BODY_BYTES = 16 * 1024;
const DEFAULT_RATE_LIMIT_WINDOW_MS = 15 * 60 * 1000;
const DEFAULT_RATE_LIMIT_MAX = 30;

function sendJson(res, statusCode, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(body),
    "Cache-Control": "no-store",
    "X-Content-Type-Options": "nosniff",
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET,POST,OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type,Authorization",
  });
  res.end(body);
}

function createRateLimiter({ windowMs = DEFAULT_RATE_LIMIT_WINDOW_MS, maxAttempts = DEFAULT_RATE_LIMIT_MAX } = {}) {
  const buckets = new Map();
  return function checkRateLimit(key) {
    if (maxAttempts <= 0) return;
    const now = Date.now();
    const existing = buckets.get(key);
    if (!existing || existing.resetAt <= now) {
      buckets.set(key, { count: 1, resetAt: now + windowMs });
      if (buckets.size > 1000) {
        for (const [k, v] of buckets) {
          if (v.resetAt <= now) buckets.delete(k);
        }
      }
      return;
    }
    existing.count += 1;
    if (existing.count > maxAttempts) {
      throw new AuthError(429, "RATE_LIMITED", "Too many authentication attempts. Please try again later.");
    }
  };
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on("data", (chunk) => {
      size += chunk.length;
      if (size > MAX_BODY_BYTES) {
        reject(new AuthError(413, "PAYLOAD_TOO_LARGE", "Request payload is too large."));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      const raw = Buffer.concat(chunks).toString("utf8").trim();
      if (!raw) {
        resolve({});
        return;
      }
      try {
        const parsed = JSON.parse(raw);
        if (parsed === null || typeof parsed !== "object" || Array.isArray(parsed)) {
          reject(new AuthError(400, "INVALID_JSON", "Request body must be a JSON object."));
          return;
        }
        resolve(parsed);
      } catch {
        reject(new AuthError(400, "INVALID_JSON", "Malformed JSON request body."));
      }
    });
    req.on("error", (err) => reject(err));
  });
}

function extractBearerToken(req) {
  const authHeader = req.headers.authorization;
  if (typeof authHeader !== "string") return null;
  const match = authHeader.match(/^Bearer\s+(.+)$/i);
  return match ? match[1].trim() : null;
}

export function createApp({
  authService,
  checkDbHealth,
  rateLimitMax = DEFAULT_RATE_LIMIT_MAX,
  rateLimitWindowMs = DEFAULT_RATE_LIMIT_WINDOW_MS,
}) {
  const checkRateLimit = createRateLimiter({
    maxAttempts: rateLimitMax,
    windowMs: rateLimitWindowMs,
  });

  return http.createServer(async (req, res) => {
    try {
      const method = req.method ?? "GET";
      const urlPath = (req.url ?? "/").split("?")[0];
      const clientIp = req.socket?.remoteAddress ?? "unknown";

      if (method === "OPTIONS") {
        res.writeHead(204, {
          "Access-Control-Allow-Origin": "*",
          "Access-Control-Allow-Methods": "GET,POST,OPTIONS",
          "Access-Control-Allow-Headers": "Content-Type,Authorization",
        });
        res.end();
        return;
      }

      if (method === "GET" && urlPath === "/health") {
        await checkDbHealth();
        sendJson(res, 200, { ok: true, database: "connected" });
        return;
      }

      if (method === "POST" && urlPath === "/api/auth/register") {
        checkRateLimit(`register:${clientIp}`);
        const body = await readJsonBody(req);
        const result = await authService.register(body);
        sendJson(res, 201, result);
        return;
      }

      if (method === "POST" && urlPath === "/api/auth/login") {
        checkRateLimit(`login:${clientIp}`);
        const body = await readJsonBody(req);
        const result = await authService.login(body);
        sendJson(res, 200, result);
        return;
      }

      if (method === "GET" && urlPath === "/api/auth/me") {
        const token = extractBearerToken(req);
        const result = await authService.getCurrentUser(token);
        sendJson(res, 200, result);
        return;
      }

      if (method === "POST" && urlPath === "/api/auth/logout") {
        const token = extractBearerToken(req);
        const result = await authService.logout(token);
        sendJson(res, 200, result);
        return;
      }

      if (method === "POST" && urlPath === "/api/auth/logout-all") {
        const token = extractBearerToken(req);
        const result = await authService.logoutAll(token);
        sendJson(res, 200, result);
        return;
      }

      if (method === "POST" && urlPath === "/api/auth/change-password") {
        const token = extractBearerToken(req);
        const body = await readJsonBody(req);
        const result = await authService.changePassword(token, body);
        sendJson(res, 200, result);
        return;
      }

      sendJson(res, 404, { error: "NOT_FOUND", message: "Route not found." });
    } catch (err) {
      if (err instanceof AuthError) {
        sendJson(res, err.statusCode, { error: err.code, message: err.message });
        return;
      }
      console.error("[chessman-auth-backend] Unexpected error:", err);
      sendJson(res, 500, { error: "INTERNAL_ERROR", message: "Internal server error." });
    }
  });
}
