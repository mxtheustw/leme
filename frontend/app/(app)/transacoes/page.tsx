import Link from "next/link";
import { api } from "@/lib/api";
import { CATEGORIES } from "@/lib/categories";
import { addMonths, money } from "@/lib/format";
import type { Account, TxRow } from "@/lib/types";
import { Icon } from "@/components/Icon";
import { TxList } from "@/components/TxList";

type Params = { q?: string; cat?: string; mes?: string; conta?: string; limite?: string; tipo?: string };

const KINDS = [
  { value: "", label: "Tudo" },
  { value: "entradas", label: "Entradas" },
  { value: "saidas", label: "Saídas" },
];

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
  const page = txs.slice(0, limit);
  // Filtro Tudo / Entradas / Saídas (controle segmentado), aplicado sobre a página carregada.
  const kind = p.tipo === "entradas" || p.tipo === "saidas" ? p.tipo : "";
  const shown = kind === "entradas" ? page.filter((t) => t.amount > 0) : kind === "saidas" ? page.filter((t) => t.amount < 0) : page;
  const kindHref = (value: string) => {
    const q = new URLSearchParams(Object.entries(p).filter(([k, v]) => v && k !== "tipo") as [string, string][]);
    if (value) q.set("tipo", value);
    const qs = q.toString();
    return qs ? `/transacoes?${qs}` : "/transacoes";
  };
  const out = shown.filter((t) => t.amount < 0).reduce((s, t) => s - t.amount, 0);
  const inc = shown.filter((t) => t.amount > 0).reduce((s, t) => s + t.amount, 0);
  const filtered = Boolean(p.q || p.cat || p.conta || p.mes);

  const more = new URLSearchParams(Object.entries(p).filter(([, v]) => v) as [string, string][]);
  more.set("limite", String(Math.min(limit + 200, 499)));

  return (
    <div className="stack">
      <div className="page-head">
        <div>
          <div className="eyebrow">{shown.length} transações{filtered ? " no filtro" : ""}</div>
          <h1>Extrato</h1>
        </div>
      </div>

      <div className="segmented" role="tablist" aria-label="Tipo de transação">
        {KINDS.map((k) => (
          <Link key={k.value} href={kindHref(k.value)} className={kind === k.value ? "on" : undefined} role="tab" aria-selected={kind === k.value} scroll={false}>
            {k.label}
          </Link>
        ))}
      </div>

      <form className="filters" method="get">
        {kind && <input type="hidden" name="tipo" value={kind} />}
        <label className="search">
          <Icon name="search" />
          <span className="sr-only">Buscar</span>
          <input type="search" name="q" placeholder="Buscar: ifood, uber, farmácia…" defaultValue={p.q} />
        </label>
        <select name="cat" defaultValue={p.cat ?? ""} aria-label="Categoria">
          <option value="">Todas as categorias</option>
          {CATEGORIES.map((c) => (
            <option key={c} value={c}>{c}</option>
          ))}
        </select>
        <select name="conta" defaultValue={p.conta ?? ""} aria-label="Conta">
          <option value="">Todas as contas</option>
          {accounts.map((a) => (
            <option key={a.id} value={a.id}>{a.name}</option>
          ))}
        </select>
        <input type="month" name="mes" defaultValue={p.mes} aria-label="Mês" />
        <div className="actions">
          <button className="btn" type="submit">Filtrar</button>
          {filtered && <Link className="btn ghost" href="/transacoes">Limpar</Link>}
        </div>
      </form>

      <div className="kpi-row">
        <div className="card kpi">
          <div className="k"><span className="icon-bubble accent"><Icon name="arrowDownLeft" /></span>Entradas</div>
          <div className="v num pos">{money(inc)}</div>
        </div>
        <div className="card kpi">
          <div className="k"><span className="icon-bubble violet"><Icon name="arrowUpRight" /></span>Saídas</div>
          <div className="v num">{money(out)}</div>
        </div>
      </div>

      <section className="card">
        <p className="tiny faint" style={{ marginBottom: 4 }}>
          Categoria errada? Toque nela para corrigir. O Leme pode lembrar a correção para compras parecidas.
        </p>
        <TxList txs={shown} editable groupByDay />
        {hasMore && limit < 499 && (
          <div style={{ textAlign: "center", marginTop: 16 }}>
            <Link className="btn ghost" href={`/transacoes?${more.toString()}`}>Carregar mais</Link>
          </div>
        )}
      </section>
    </div>
  );
}
