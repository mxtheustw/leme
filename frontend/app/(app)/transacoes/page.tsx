import Link from "next/link";
import { requireUser } from "@/lib/auth";
import { CATEGORIES } from "@/lib/categories";
import { money, monthStart } from "@/lib/format";
import { getAccounts, listTransactions } from "@/lib/queries";
import { TxList } from "@/components/TxList";

type Params = { q?: string; cat?: string; mes?: string; conta?: string; limite?: string };

export default async function Transactions({ searchParams }: { searchParams: Promise<Params> }) {
  const user = await requireUser();
  const p = await searchParams;
  const limit = Math.min(Number(p.limite) || 100, 2000);
  const validMonth = p.mes && /^\d{4}-\d{2}$/.test(p.mes) ? `${p.mes}-01` : undefined;

  const [txs, accounts] = await Promise.all([
    listTransactions(user.id, {
      q: p.q?.trim() || undefined,
      cat: p.cat || undefined,
      account: p.conta || undefined,
      from: validMonth,
      to: validMonth ? monthStart(validMonth, 1) : undefined,
      limit: limit + 1,
    }),
    getAccounts(user.id),
  ]);
  const hasMore = txs.length > limit;
  const shown = txs.slice(0, limit);
  const out = shown.filter((t) => t.amount < 0).reduce((s, t) => s - t.amount, 0);
  const inc = shown.filter((t) => t.amount > 0).reduce((s, t) => s + t.amount, 0);

  const more = new URLSearchParams(Object.entries(p).filter(([, v]) => v) as [string, string][]);
  more.set("limite", String(limit + 200));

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
        {hasMore && (
          <div style={{ textAlign: "center", marginTop: 12 }}>
            <Link className="btn ghost" href={`/transacoes?${more.toString()}`}>Carregar mais</Link>
          </div>
        )}
      </div>
    </div>
  );
}
