import Link from "next/link";
import { categoryIcon } from "@/lib/categories";
import { money } from "@/lib/format";
import { Icon } from "./Icon";

/**
 * "Para onde foi o dinheiro": ranking em barras horizontais.
 * Barras comparam tamanhos melhor que fatias de rosca, e uma cor só (magnitude)
 * evita precisar de 20 cores distinguíveis. Cada linha mostra valor e % por escrito.
 */
export function CategoryRank({ data, month, limit = 6 }: { data: { category: string; total: number; count: number }[]; month: string; limit?: number }) {
  const total = data.reduce((s, d) => s + d.total, 0);
  if (!total) {
    return (
      <div className="empty">
        <span className="icon-bubble"><Icon name="inbox" /></span>
        Sem gastos neste período.
      </div>
    );
  }
  const top = data.slice(0, limit);
  const rest = data.slice(limit);
  const rows = rest.length
    ? [...top, { category: `Outras ${rest.length} categorias`, total: rest.reduce((s, d) => s + d.total, 0), count: 0, folded: true }]
    : top;
  const max = Math.max(...rows.map((r) => r.total));

  return (
    <ul className="rank">
      {rows.map((d) => {
        const folded = "folded" in d;
        const pct = Math.round((d.total / total) * 100);
        const href = folded ? `/transacoes?mes=${month}` : `/transacoes?mes=${month}&cat=${encodeURIComponent(d.category)}`;
        return (
          <li key={d.category}>
            <Link href={href}>
              <span className="cat-icon sm" aria-hidden>{folded ? "⋯" : categoryIcon(d.category)}</span>
              <div style={{ minWidth: 0 }}>
                <div className="name">
                  <span>{d.category}</span>
                  <span>{pct}%</span>
                </div>
                <div className="track"><div className="fill" style={{ width: `${Math.max((d.total / max) * 100, 2)}%` }} /></div>
              </div>
              <span className="value num">{money(d.total)}</span>
            </Link>
          </li>
        );
      })}
    </ul>
  );
}
