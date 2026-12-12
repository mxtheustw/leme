import Link from "next/link";
import { api } from "@/lib/api";
import { CATEGORIES } from "@/lib/categories";
import { addMonths, money } from "@/lib/format";
import type { Account, TxRow } from "@/lib/types";
import { TxList } from "@/components/TxList";

type Params = { q?: string; cat?: string; mes?: string; conta?: string; limite?: string };

export default async function Transactions({ searchParams }: { searchParams: Promise<Params> }) {
  const p = await searchParams;
  // A API devolve no máximo 500; pedimos um a mais para saber se existe próxima página.
  const limit = Math.min(Number(p.limite) || 100, 499);
  const month = p.mes && /^\d{4}-\d{2}$/.test(p.mes) ? p.mes : undefined;

  const query = new URLSearchParams({ limit: String(limit + 1) });
  if (p.q?.trim()) query.set("q", p.q.trim());
  if (p.cat) query.set("category", p.cat);
  if (p.conta) query.set("account", p.conta);
  if (month) {
    query.set("from", `${month}-01`);
    query.set("to", `${addMonths(month, 1)}-01`);
  }

  const [txs, accounts] = await Promise.all([
    api<TxRow[]>(`/api/transactions?${query}`),
    api<Account[]>("/api/accounts"),
  ]);
  const hasMore = txs.length > limit;
  const shown = txs.slice(0, limit);
  const out = shown.filter((t) => t.amount < 0).reduce((s, t) => s - t.amount, 0);
  const inc = shown.filter((t) => t.amount > 0).reduce((s, t) => s + t.amount, 0);

  const more = new URLSearchParams(Object.entries(p).filter(([, v]) => v) as [string, string][]);
  more.set("limite", String(Math.min(limit + 200, 499)));

  return (
    <div>
      <div className="header">
        <div>
          <h1>Transações</h1>
          <p className="muted" style={{ margin: 0 }}>
            {shown.length} itens · saídas {money(out)} · entradas {money(inc)}
          </p>
        </div>
      </div>

      <form className="filters" method="get">
        <input type="search" name="q" placeholder="Buscar (ex.: ifood, uber, farmácia)" defaultValue={p.q} />
        <select name="cat" defaultValue={p.cat ?? ""}>
          <option value="">Todas as categorias</option>
          {CATEGORIES.map((c) => (
            <option key={c} value={c}>{c}</option>
          ))}
        </select>
        <select name="conta" defaultValue={p.conta ?? ""}>
          <option value="">Todas as contas</option>
          {accounts.map((a) => (
            <option key={a.id} value={a.id}>{a.name}</option>
          ))}
        </select>
        <input type="month" name="mes" defaultValue={p.mes} />
        <button className="btn" type="submit">Filtrar</button>
        {(p.q || p.cat || p.conta || p.mes) && <Link className="btn ghost" href="/transacoes">Limpar</Link>}
      </form>

      <div className="card">
        <p className="small muted" style={{ marginTop: 0 }}>
          Toque na categoria para corrigir. O Leme pode lembrar a correção para compras parecidas.
        </p>
        <TxList txs={shown} editable groupByDay />
        {hasMore && limit < 499 && (
          <div style={{ textAlign: "center", marginTop: 12 }}>
            <Link className="btn ghost" href={`/transacoes?${more.toString()}`}>Carregar mais</Link>
          </div>
        )}
      </div>
    </div>
  );
}
