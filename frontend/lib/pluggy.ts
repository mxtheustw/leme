// Cliente mínimo da API da Pluggy (sem SDK). Docs: https://docs.pluggy.ai
const BASE = "https://api.pluggy.ai";

let cached: { key: string; exp: number } | null = null;

async function apiKey(): Promise<string> {
  if (cached && cached.exp > Date.now()) return cached.key;
  const clientId = process.env.PLUGGY_CLIENT_ID;
  const clientSecret = process.env.PLUGGY_CLIENT_SECRET;
  if (!clientId || !clientSecret) throw new Error("PLUGGY_CLIENT_ID/PLUGGY_CLIENT_SECRET não configurados");
  const res = await fetch(`${BASE}/auth`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ clientId, clientSecret }),
    cache: "no-store",
  });
  if (!res.ok) throw new Error(`Pluggy /auth falhou (${res.status}): ${await res.text()}`);
  const data = (await res.json()) as { apiKey: string };
  // A chave vale 2h; renovamos antes disso
  cached = { key: data.apiKey, exp: Date.now() + 90 * 60 * 1000 };
  return data.apiKey;
}

async function get<T>(pathAndQuery: string): Promise<T> {
  const res = await fetch(`${BASE}${pathAndQuery}`, {
    headers: { "X-API-KEY": await apiKey() },
    cache: "no-store",
  });
  if (!res.ok) throw new Error(`Pluggy ${pathAndQuery.split("?")[0]} falhou (${res.status}): ${await res.text()}`);
  return (await res.json()) as T;
}

export type PluggyItem = {
  id: string;
  status: string;
  connector?: { name?: string };
  lastUpdatedAt?: string;
};

export type PluggyAccount = {
  id: string;
  type: "BANK" | "CREDIT" | string;
  subtype?: string;
  name: string;
  marketingName?: string | null;
  number?: string;
  balance: number;
  creditData?: { creditLimit?: number | null; availableCreditLimit?: number | null } | null;
};

export type PluggyTransaction = {
  id: string;
  accountId: string;
  description: string;
  amount: number;
  date: string;
  type: "DEBIT" | "CREDIT" | string;
  status?: string;
  category?: string | null;
  merchant?: { name?: string | null; businessName?: string | null } | null;
};

export function getItem(itemId: string) {
  return get<PluggyItem>(`/items/${encodeURIComponent(itemId)}`);
}

export async function listAccounts(itemId: string) {
  const data = await get<{ results: PluggyAccount[] }>(`/accounts?itemId=${encodeURIComponent(itemId)}`);
  return data.results;
}

// GET /v2/transactions com paginação por cursor. "next" vem como query string pronta
// (ex.: "?accountId=...&after=...") e deve ser anexada exatamente como veio.
export async function listTransactions(accountId: string, dateFrom: string, dateTo: string, maxPages = 20) {
  const all: PluggyTransaction[] = [];
  const first = new URLSearchParams({ accountId, dateFrom, dateTo, pageSize: "500" });
  let query: string | null = `?${first.toString()}`;
  for (let page = 0; query && page < maxPages; page++) {
    const data: { results: PluggyTransaction[]; next?: string | null } = await get(`/v2/transactions${query}`);
    all.push(...data.results);
    const next = data.next ?? null;
    query = next ? (next.startsWith("?") ? next : `?${next.split("?").pop()}`) : null;
  }
  return all;
}
