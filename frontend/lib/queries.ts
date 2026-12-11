import { sql } from "./db";
import { addDays, monthStart, todayISO } from "./format";

const notNeutral = () => sql`COALESCE(category, '') NOT IN ('Transferências', 'Investimentos', 'Pagamento de fatura')`;

export type Account = {
  id: string;
  name: string;
  type: string;
  subtype: string | null;
  balance: number;
  credit_limit: number | null;
  available_credit: number | null;
  updated_at: Date;
};

export type TxRow = {
  id: string;
  date: string;
  description: string;
  merchant: string | null;
  amount: number;
  category: string | null;
  category_source: string | null;
  account_name: string;
};

export function getAccounts(userId: number) {
  return sql<Account[]>`
    SELECT id, name, type, subtype, balance, credit_limit, available_credit, updated_at
    FROM accounts WHERE user_id = ${userId} ORDER BY type, name`;
}

export async function monthTotals(userId: number, from: string, to: string) {
  const [r] = await sql<{ spent: number; income: number }[]>`
    SELECT
      COALESCE(-SUM(amount) FILTER (WHERE amount < 0 AND COALESCE(category,'') NOT IN ('Salário','Outras receitas')), 0)::numeric AS spent,
      COALESCE(SUM(amount) FILTER (WHERE amount > 0), 0)::numeric AS income
    FROM transactions
    WHERE user_id = ${userId} AND date >= ${from} AND date < ${to} AND ${notNeutral()}`;
  return r;
}

export function byCategory(userId: number, from: string, to: string) {
  return sql<{ category: string; total: number; n: number }[]>`
    SELECT COALESCE(category, 'Outros') AS category, -SUM(amount)::numeric AS total, COUNT(*)::int AS n
    FROM transactions
    WHERE user_id = ${userId} AND date >= ${from} AND date < ${to} AND amount < 0
      AND ${notNeutral()} AND COALESCE(category,'') NOT IN ('Salário','Outras receitas')
    GROUP BY 1 HAVING -SUM(amount) > 0 ORDER BY 2 DESC`;
}

export async function lastMonths(userId: number, endMonthStart: string, months = 6) {
  const from = monthStart(endMonthStart, -(months - 1));
  const to = monthStart(endMonthStart, 1);
  const rows = await sql<{ ym: string; spent: number; income: number }[]>`
    SELECT to_char(date, 'YYYY-MM') AS ym,
      COALESCE(-SUM(amount) FILTER (WHERE amount < 0 AND COALESCE(category,'') NOT IN ('Salário','Outras receitas')), 0)::numeric AS spent,
      COALESCE(SUM(amount) FILTER (WHERE amount > 0), 0)::numeric AS income
    FROM transactions
    WHERE user_id = ${userId} AND date >= ${from} AND date < ${to} AND ${notNeutral()}
    GROUP BY 1`;
  const map = new Map(rows.map((r) => [r.ym, r]));
  return Array.from({ length: months }, (_, i) => {
    const ym = monthStart(from, i).slice(0, 7);
    return { ym, spent: map.get(ym)?.spent ?? 0, income: map.get(ym)?.income ?? 0 };
  });
}

export function recentTransactions(userId: number, limit = 8) {
  return listTransactions(userId, { limit });
}

export function listTransactions(
  userId: number,
  f: { q?: string; cat?: string; from?: string; to?: string; account?: string; limit?: number },
) {
  return sql<TxRow[]>`
    SELECT t.id, t.date, t.description, t.merchant, t.amount, t.category, t.category_source, a.name AS account_name
    FROM transactions t JOIN accounts a ON a.id = t.account_id
    WHERE t.user_id = ${userId}
      ${f.q ? sql`AND (t.description ILIKE ${"%" + f.q + "%"} OR t.merchant ILIKE ${"%" + f.q + "%"})` : sql``}
      ${f.cat ? sql`AND t.category = ${f.cat}` : sql``}
      ${f.from ? sql`AND t.date >= ${f.from}` : sql``}
      ${f.to ? sql`AND t.date < ${f.to}` : sql``}
      ${f.account ? sql`AND t.account_id = ${f.account}` : sql``}
    ORDER BY t.date DESC, t.created_at DESC
    LIMIT ${f.limit ?? 100}`;
}

export function alerts(userId: number, limit = 30) {
  return sql<{ id: number; kind: string; title: string; body: string; read: boolean; created_at: Date }[]>`
    SELECT id, kind, title, body, read, created_at FROM alerts
    WHERE user_id = ${userId} ORDER BY created_at DESC LIMIT ${limit}`;
}

export function items(userId: number) {
  return sql<{ id: string; label: string | null; last_sync_at: Date | null; last_error: string | null }[]>`
    SELECT id, label, last_sync_at, last_error FROM items WHERE user_id = ${userId} ORDER BY created_at`;
}

export function currentRange(mes?: string) {
  const today = todayISO();
  const valid = mes && /^\d{4}-\d{2}$/.test(mes) ? `${mes}-01` : monthStart(today);
  return { from: valid, to: monthStart(valid, 1), today, isCurrent: valid === monthStart(today), last30: addDays(today, -30) };
}
