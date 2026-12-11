"use server";
import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";
import { sql } from "@/lib/db";
import { createSession, destroySession, requireUser, verifyPassword } from "@/lib/auth";
import { getItem } from "@/lib/pluggy";
import { syncUser } from "@/lib/sync";
import { descriptionKey, isCategory } from "@/lib/categories";

export async function login(form: FormData) {
  const email = String(form.get("email") ?? "").trim().toLowerCase();
  const password = String(form.get("password") ?? "");
  const [user] = await sql<{ id: number; password_hash: string }[]>`SELECT id, password_hash FROM users WHERE email = ${email}`;
  if (!user || !verifyPassword(password, user.password_hash)) redirect("/login?erro=1");
  await createSession(user.id);
  redirect("/");
}

export async function logout() {
  await destroySession();
  redirect("/login");
}

export async function addItem(form: FormData) {
  const user = await requireUser();
  const id = String(form.get("itemId") ?? "").trim();
  const label = String(form.get("label") ?? "").trim() || null;
  if (!/^[0-9a-f-]{36}$/i.test(id)) redirect("/config?erro=" + encodeURIComponent("O ID do item deve ser um UUID (36 caracteres)."));
  let name = label;
  try {
    const item = await getItem(id);
    name = label ?? item.connector?.name ?? null;
  } catch (e) {
    redirect("/config?erro=" + encodeURIComponent("A Pluggy não encontrou esse item: " + (e as Error).message.slice(0, 200)));
  }
  await sql`
    INSERT INTO items (id, user_id, label) VALUES (${id}, ${user.id}, ${name})
    ON CONFLICT (id) DO NOTHING`;
  revalidatePath("/config");
  redirect("/config?ok=" + encodeURIComponent("Conexão adicionada. Clique em Sincronizar agora."));
}

export async function removeItem(form: FormData) {
  const user = await requireUser();
  await sql`DELETE FROM items WHERE id = ${String(form.get("itemId"))} AND user_id = ${user.id}`;
  revalidatePath("/", "layout");
  redirect("/config");
}

export async function syncNow() {
  const user = await requireUser();
  const r = await syncUser(user.id);
  revalidatePath("/", "layout");
  const msg = r.errors.length
    ? `Sincronização com erros: ${r.errors.join(" | ")}`
    : `Pronto: ${r.accounts} contas, ${r.transactions} transações lidas, ${r.categorized} categorizadas, ${r.newAlerts} alertas novos.`;
  redirect(`/config?${r.errors.length ? "erro" : "ok"}=${encodeURIComponent(msg.slice(0, 600))}`);
}

export async function setCategory(txId: string, category: string, remember: boolean) {
  const user = await requireUser();
  if (!isCategory(category)) return;
  const [tx] = await sql<{ description: string }[]>`
    UPDATE transactions SET category = ${category}, category_source = 'user'
    WHERE id = ${txId} AND user_id = ${user.id} RETURNING description`;
  if (tx && remember) {
    const key = descriptionKey(tx.description);
    if (key.length >= 3) {
      await sql`
        INSERT INTO rules (user_id, key, category) VALUES (${user.id}, ${key}, ${category})
        ON CONFLICT (user_id, key) DO UPDATE SET category = EXCLUDED.category`;
      // Aplica às outras transações parecidas que você não corrigiu à mão
      const others = await sql<{ id: string; description: string }[]>`
        SELECT id, description FROM transactions
        WHERE user_id = ${user.id} AND COALESCE(category_source, '') <> 'user'`;
      const ids = others.filter((o) => descriptionKey(o.description) === key).map((o) => o.id);
      if (ids.length) {
        await sql`UPDATE transactions SET category = ${category}, category_source = 'rule' WHERE id IN ${sql(ids)}`;
      }
    }
  }
  revalidatePath("/", "layout");
}

export async function markAlertsRead() {
  const user = await requireUser();
  await sql`UPDATE alerts SET read = true WHERE user_id = ${user.id}`;
  revalidatePath("/", "layout");
}

export async function saveTelegram(form: FormData) {
  const user = await requireUser();
  const chatId = String(form.get("chatId") ?? "").trim() || null;
  await sql`UPDATE users SET telegram_chat_id = ${chatId} WHERE id = ${user.id}`;
  redirect("/config?ok=" + encodeURIComponent("Telegram salvo."));
}
