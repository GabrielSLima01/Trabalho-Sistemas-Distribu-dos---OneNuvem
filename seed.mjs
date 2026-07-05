import fs from "node:fs";
import path from "node:path";
import process from "node:process";
import bcrypt from "bcryptjs";
import pg from "pg";

const projectDir = path.dirname(new URL(import.meta.url).pathname).replace(/^\/([A-Za-z]:)/, "$1");
const envPath = fs.existsSync(path.join(projectDir, "server.env"))
  ? path.join(projectDir, "server.env")
  : path.join(projectDir, "server.env.example");

const config = Object.fromEntries(
  fs.readFileSync(envPath, "utf8")
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter((line) => line && !line.startsWith("#") && line.includes("="))
    .map((line) => {
      const separator = line.indexOf("=");
      return [
        line.slice(0, separator).trim(),
        line.slice(separator + 1).trim().replace(/^['"]|['"]$/g, ""),
      ];
    }),
);

const email = "teste@onenuvem.local";
const password = "Teste@123";
const fullName = "Usuario de Teste";
const quotaBytes = "1073741824";
const databaseUrl = new URL(config.DATABASE_URL.replace(/^jdbc:/, ""));
const databaseConfig = {
  host: databaseUrl.hostname,
  port: databaseUrl.port ? Number(databaseUrl.port) : 5432,
  database: databaseUrl.pathname.slice(1),
  user: config.DATABASE_USER,
  password: config.DATABASE_PASSWORD,
};
let client = new pg.Client(databaseConfig);

try {
  try {
    await client.connect();
  } catch (error) {
    if (error.code !== "3D000") throw error;

    const adminClient = new pg.Client({ ...databaseConfig, database: "postgres" });
    await adminClient.connect();
    try {
      const databaseName = databaseConfig.database.replaceAll('"', '""');
      await adminClient.query(`CREATE DATABASE "${databaseName}"`);
    } finally {
      await adminClient.end();
    }

    client = new pg.Client(databaseConfig);
    await client.connect();
  }

  await client.query(`
    CREATE TABLE IF NOT EXISTS users (
      id UUID PRIMARY KEY,
      full_name VARCHAR(160) NOT NULL,
      email VARCHAR(160) NOT NULL UNIQUE,
      password_hash VARCHAR(120) NOT NULL,
      quota_bytes BIGINT NOT NULL,
      created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
    )
  `);

  await client.query("DELETE FROM users WHERE email = $1", ["admin@onenuvem.local"]);
  const passwordHash = (await bcrypt.hash(password, 12)).replace(/^\$2b\$/, "$2a$");
  await client.query(
    `INSERT INTO users (id, full_name, email, password_hash, quota_bytes)
     VALUES (gen_random_uuid(), $1, $2, $3, $4)
     ON CONFLICT (email) DO UPDATE SET
       full_name = EXCLUDED.full_name,
       password_hash = EXCLUDED.password_hash,
       quota_bytes = EXCLUDED.quota_bytes`,
    [fullName, email, passwordHash, quotaBytes],
  );

  console.log("\nLogin de teste criado/atualizado:");
  console.log(`Email: ${email}`);
  console.log(`Senha: ${password}\n`);
} finally {
  await client.end();
}
