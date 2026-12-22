import { categoryIcon } from "@/lib/categories";
import { dateBR, dayLabel, money } from "@/lib/format";
import type { TxRow } from "@/lib/types";
import { CategorySelect } from "./CategorySelect";
import { Icon } from "./Icon";

function title(t: TxRow) {
  const raw = t.merchant || t.description;
  return raw.toLowerCase().replace(/(^|\s)\S/g, (c) => c.toUpperCase());
}

function signed(n: number) {
  return `${n > 0 ? "+" : "−"} ${money(Math.abs(n))}`;
}

export function TxList({ txs, editable = false, groupByDay = false }: { txs: TxRow[]; editable?: boolean; groupByDay?: boolean }) {
  if (!txs.length) {
    return (
      <div className="empty">
        <span className="icon-bubble"><Icon name="search" /></span>
        Nenhuma transação encontrada.
      </div>
    );
  }

  // Agrupa por dia mantendo a ordem que veio da API (mais recentes primeiro).
  const groups: { day: string; items: TxRow[] }[] = [];
  for (const t of txs) {
    const day = t.date.slice(0, 10);
    const last = groups[groups.length - 1];
    if (groupByDay && last?.day === day) last.items.push(t);
    else if (groupByDay || !groups.length) groups.push({ day, items: [t] });
    else last.items.push(t);
  }

  return (
    <div>
      {groups.map((g) => {
        const net = g.items.reduce((s, t) => s + t.amount, 0);
        return (
          <section key={g.day + g.items[0].id}>
            {groupByDay && (
              <div className="day-head">
                <span>{dayLabel(g.day)}</span>
                <span className="num">{signed(net)}</span>
              </div>
            )}
            <ul className="list">
              {g.items.map((t) => {
                const cat = t.category ?? "Outros";
                return (
                  <li key={t.id} className="item">
                    <span className="cat-icon" aria-hidden>{categoryIcon(t.category)}</span>
                    <div style={{ minWidth: 0 }}>
                      <div className="item-title" title={t.description}>{title(t)}</div>
                      <div className="item-meta">
                        {editable ? <CategorySelect txId={t.id} value={t.category} /> : <span>{cat}</span>}
                        <span className={editable ? "hide-sm" : undefined}>· {t.accountName}</span>
                        {!groupByDay && <span>· {dateBR(t.date)}</span>}
                      </div>
                    </div>
                    <span className={t.amount > 0 ? "item-amount in" : "item-amount"}>{signed(t.amount)}</span>
                  </li>
                );
              })}
            </ul>
          </section>
        );
      })}
    </div>
  );
}
