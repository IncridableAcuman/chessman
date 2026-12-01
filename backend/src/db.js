import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Pool } from "pg";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SCHEMA_PATH = path.resolve(__dirname, "..", "sql", "schema.sql");

/**
 * Normalizes Neon PostgreSQL connection strings so pg-connection-string uses
 * explicit verify-full SSL semantics without emitting deprecation warnings.
 */
export function normalizeDatabaseUrl(databaseUrl) {
  try {
    const parsed = new URL(databaseUrl);
    const sslMode = parsed.searchParams.get("sslmode");
    const useLibpqCompat = parsed.searchParams.get("uselibpqcompat");
    if (!useLibpqCompat && (sslMode === "require" || sslMode === "prefer" || sslMode === "verify-ca")) {
      parsed.searchParams.set("sslmode", "verify-full");
    }
    return parsed.toString();
  } catch {
    return databaseUrl;
  }
}

export function createPool(databaseUrl) {
  return new Pool({
    connectionString: normalizeDatabaseUrl(databaseUrl),
    max: 10,
    idleTimeoutMillis: 30_000,
    connectionTimeoutMillis: 10_000,
  });
}

export async function ensureSchema(pool) {
  const schemaSql = fs.readFileSync(SCHEMA_PATH, "utf8");
  await pool.query(schemaSql);
}
