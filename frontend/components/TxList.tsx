import { COLORS } from "@/lib/categories";
import { dateBR, money } from "@/lib/format";
import type { TxRow } from "@/lib/queries";
import { CategorySelect } from "./CategorySelect";

function title(t: TxRow) {
  const raw = t.merchant || t.description;
  return raw.toLowerCase().replace(/(^|\s)\S/g, (c) => c.toUpperCase());
}

export function TxList({ txs, editable = false, groupByDay = false }: { txs: TxRow[]; editable?: boolean; groupByDay?: boolean }) {
  if (!txs.length) return <p className="muted">Nenhuma transação encontrada.</p>;
  let lastDay = "";
  return (
    <ul className="tx-list">
      {txs.map((t) => {
        const day = t.date.slice(0, 10);
        const header = groupByDay && day !== lastDay ? <li className="day-label">{dateBR(day)}</li> : null;
        lastDay = day;
        const cat = t.category ?? "Outros";
        return (
          <FragmentRow key={t.id} header={header}>
            <li className="tx">
              <span className="tx-icon" style={{ background: COLORS[cat] ?? "#888" }} aria-hidden>
                {cat.slice(0, 1)}
              </span>
              <div style={{ minWidth: 0 }}>
                <div className="tx-desc" title={t.description}>{title(t)}</div>
                <div className="tx-meta">
                  {editable ? <CategorySelect txId={t.id} value={t.category} /> : <span>{cat}</span>}
                  <span>· {t.account_name}</span>
                  {!groupByDay && <span>· {dateBR(day)}</span>}
                </div>
              </div>
              <span className={`tx-amount ${t.amount > 0 ? "pos" : ""}`}>
                {t.amount > 0 ? "+" : "−"} {money(Math.abs(t.amount))}
              </span>
            </li>
          </FragmentRow>
        );
      })}
    </ul>
  );
}

function FragmentRow({ header, children }: { header: React.ReactNode; children: React.ReactNode }) {
  return (
    <>
      {header}
      {children}
    </>
  );
}
