import { Pool } from "pg";
import { env, hasDatabaseConfig } from "@/lib/env";

export type DatabaseQueryExecutor = Pick<Pool, "query">;

declare global {
  var __genehubPool__: Pool | undefined;
}

function shouldUseSsl(connectionString: string) {
  return env.isProduction || /neon\.tech|sslmode=require/i.test(connectionString);
}

function createPool() {
  return new Pool({
    connectionString: env.databaseUrl,
    ssl: shouldUseSsl(env.databaseUrl) ? { rejectUnauthorized: false } : undefined,
    max: 10,
    idleTimeoutMillis: 30_000,
    connectionTimeoutMillis: 10_000
  });
}

export const db = hasDatabaseConfig()
  ? global.__genehubPool__ ?? (global.__genehubPool__ = createPool())
  : null;

export function assertDatabase() {
  if (!db) {
    throw new Error("DATABASE_NOT_CONFIGURED");
  }

  return db;
}
