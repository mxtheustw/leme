// Cria (ou atualiza a senha de) um usuário.
// Uso: npm run user:create -- "Seu Nome" voce@email.com suaSenha
import { randomBytes, scryptSync } from "node:crypto";
import postgres from "postgres";

const [name, email, password] = process.argv.slice(2);
if (!name || !email || !password) {
  console.error('Uso: npm run user:create -- "Nome" email@exemplo.com senha');
  process.exit(1);
}
if (password.length < 8) {
  console.error("Use uma senha com pelo menos 8 caracteres.");
  process.exit(1);
}

const salt = randomBytes(16).toString("hex");
const hash = scryptSync(password, salt, 64).toString("hex");
const sql = postgres(process.env.DATABASE_URL, { ssl: "require" });

try {
  const [user] = await sql`
    INSERT INTO users (name, email, password_hash)
    VALUES (${name}, ${email.toLowerCase()}, ${`${salt}:${hash}`})
    ON CONFLICT (email) DO UPDATE SET name = EXCLUDED.name, password_hash = EXCLUDED.password_hash
    RETURNING id, name, email`;
  console.log(`Usuário pronto: #${user.id} ${user.name} <${user.email}>`);
} finally {
  await sql.end();
}
