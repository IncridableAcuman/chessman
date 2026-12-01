import { createApp } from "./app.js";
import { createAuthService } from "./authService.js";
import { loadConfig } from "./config.js";
import { createPool, ensureSchema } from "./db.js";

async function main() {
  const config = loadConfig();
  const pool = createPool(config.databaseUrl);

  await ensureSchema(pool);

  const authService = createAuthService({
    pool,
    jwtSecret: config.jwtSecret,
    sessionTtlSeconds: config.sessionTtlSeconds,
  });

  const server = createApp({
    authService,
    checkDbHealth: async () => {
      await pool.query("SELECT 1");
    },
  });

  server.listen(config.port, "0.0.0.0", () => {
    console.log(`[chessman-auth-backend] Listening on http://0.0.0.0:${config.port} (Neon DB connected)`);
  });

  const shutdown = async () => {
    server.close(async () => {
      await pool.end();
      process.exit(0);
    });
  };

  process.on("SIGINT", shutdown);
  process.on("SIGTERM", shutdown);
}

main().catch((err) => {
  console.error("[chessman-auth-backend] Failed to start:", err);
  process.exit(1);
});
