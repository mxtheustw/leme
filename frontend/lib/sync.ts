import { sql } from "./db";
import { listAccounts, listTransactions } from "./pluggy";
import { categorizePending } from "./categorize";
import { buildAlerts, detectSubscriptions, type Tx } from "./insights";
import { addDays, todayISO, toISODate } from "./format";
import { sendTelegram } from "./telegram";

export type SyncReport = { items: number; accounts: number; transactions: number; categorized: number; newAlerts: number; errors: string[] };

export async function syncUser(userId: number): Promise<SyncReport> {
  const report: SyncReport = { items: 0, accounts: 0, transactions: 0, categorized: 0, newAlerts: 0, errors: [] };
  const items = await sql<{ id: string; last_sync_at: Date | null }[]>`
    SELECT id, last_sync_at FROM items WHERE user_id = ${userId}`;
  const today = todayISO();

  for (const item of items) {
    try {
      // Primeira vez: 12 meses de histórico. Depois: só os últimos 20 dias (pega ajustes e pendentes).
      const from = item.last_sync_at ? addDays(toISODate(item.last_sync_at), -20) : addDays(today, -365);
      const accounts = await listAccounts(item.id);
      for (const a of accounts) {
        await sql`
          INSERT INTO accounts (id, item_id, user_id, name, type, subtype, number, balance, credit_limit, available_credit, updated_at)
          VALUES (${a.id}, ${item.id}, ${userId}, ${a.marketingName || a.name}, ${a.type}, ${a.subtype ?? null},
                  ${a.number ?? null}, ${a.balance ?? 0}, ${a.creditData?.creditLimit ?? null},
                  ${a.creditData?.availableCreditLimit ?? null}, now())
          ON CONFLICT (id) DO UPDATE SET
            name = EXCLUDED.name, balance = EXCLUDED.balance, credit_limit = EXCLUDED.credit_limit,
            available_credit = EXCLUDED.available_credit, updated_at = now()`;

        const txs = await listTransactions(a.id, from, today);
        const rows = txs.map((t) => {
          // Normaliza o sinal: DEBIT sempre negativo, CREDIT sempre positivo
          const abs = Math.abs(Number(t.amount));
          const amount = t.type === "DEBIT" ? -abs : t.type === "CREDIT" ? abs : Number(t.amount);
          return {
            id: t.id,
            user_id: userId,
            account_id: a.id,
            date: t.date.slice(0, 10),
            description: t.description || "(sem descrição)",
            amount,
            merchant: t.merchant?.businessName || t.merchant?.name || null,
            pluggy_category: t.category ?? null,
            status: t.status ?? null,
          };
        });
        for (let i = 0; i < rows.length; i += 500) {
          const chunk = rows.slice(i, i + 500);
          await sql`
            INSERT INTO transactions ${sql(chunk, "id", "user_id", "account_id", "date", "description", "amount", "merchant", "pluggy_category", "status")}
            ON CONFLICT (id) DO UPDATE SET
              date = EXCLUDED.date, description = EXCLUDED.description, amount = EXCLUDED.amount,
              merchant = EXCLUDED.merchant, status = EXCLUDED.status`;
        }
        report.accounts++;
        report.transactions += rows.length;
      }
      await sql`UPDATE items SET last_sync_at = now(), last_error = NULL WHERE id = ${item.id}`;
      report.items++;
    } catch (e) {
      const msg = (e as Error).message.slice(0, 500);
      report.errors.push(`${item.id}: ${msg}`);
      await sql`UPDATE items SET last_error = ${msg} WHERE id = ${item.id}`;
    }
  }

  report.categorized = await categorizePending(userId);
  report.newAlerts = await refreshAlerts(userId);
  return report;
}

export async function loadTxs(userId: number, sinceDays = 400): Promise<Tx[]> {
  const since = addDays(todayISO(), -sinceDays);
  const rows = await sql<{ id: string; date: Date | string; description: string; amount: number; category: string | null }[]>`
    SELECT id, date, description, amount, category FROM transactions
    WHERE user_id = ${userId} AND date >= ${since} ORDER BY date`;
  return rows.map((r) => ({ ...r, date: toISODate(r.date) }));
}

async function refreshAlerts(userId: number) {
  const today = todayISO();
  const txs = await loadTxs(userId);
  const drafts = buildAlerts(txs, detectSubscriptions(txs, today), today);
  if (!drafts.length) return 0;
  const inserted = await sql<{ title: string; body: string }[]>`
    INSERT INTO alerts ${sql(drafts.map((d) => ({ ...d, user_id: userId })), "user_id", "key", "kind", "title", "body")}
    ON CONFLICT (user_id, key) DO NOTHING
    RETURNING title, body`;

  if (inserted.length) {
    const [user] = await sql<{ telegram_chat_id: string | null }[]>`SELECT telegram_chat_id FROM users WHERE id = ${userId}`;
    if (user?.telegram_chat_id) {
      const text = inserted.map((a) => `🔔 ${a.title}\n${a.body}`).join("\n\n");
      await sendTelegram(user.telegram_chat_id, text).catch((e) => console.error("Telegram:", e.message));
    }
  }
  return inserted.length;
}
