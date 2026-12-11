// Cria as tabelas no banco. Uso: npm run db:setup
import { readFileSync } from "node:fs";
import postgres from "postgres";

const sql = postgres(process.env.DATABASE_URL, { ssl: "require" });
const schema = readFileSync(new URL("../db/schema.sql", import.meta.url), "utf8");

try {
  await sql.unsafe(schema);
  console.log("Tabelas criadas/atualizadas com sucesso.");
} catch (err) {
  console.error("Erro ao criar tabelas:", err.message);
  process.exitCode = 1;
} finally {
  await sql.end();
}
