import { loadConfig } from "./config.js";
import { createPool, ensureSchema } from "./db.js";

async function main() {
  const config = loadConfig();
  const pool = createPool(config.databaseUrl);
  try {
    await ensureSchema(pool);
    const tables = await pool.query(
      `SELECT tablename
       FROM pg_tables
       WHERE schemaname = 'public'
       ORDER BY tablename`,
    );
    console.log("Applied schema. Public tables:", tables.rows.map((r) => r.tablename));
  } finally {
    await pool.end();
  }
}

main().catch((err) => {
  console.error("Migration failed:", err);
  process.exit(1);
});
