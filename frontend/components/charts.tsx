import { COLORS } from "@/lib/categories";
import { money, monthLabel } from "@/lib/format";

export function Donut({ data }: { data: { category: string; total: number }[] }) {
  const total = data.reduce((s, d) => s + d.total, 0);
  if (!total) return <p className="muted">Sem gastos neste período.</p>;
  const r = 70;
  const c = 2 * Math.PI * r;
  let offset = 0;
  return (
    <div className="donut">
      <svg viewBox="0 0 180 180" role="img" aria-label="Gastos por categoria">
        <circle cx="90" cy="90" r={r} fill="none" stroke="var(--line)" strokeWidth="22" />
        {data.map((d) => {
          const len = (d.total / total) * c;
          const el = (
            <circle
              key={d.category}
              cx="90"
              cy="90"
              r={r}
              fill="none"
              stroke={COLORS[d.category] ?? "#888"}
              strokeWidth="22"
              strokeDasharray={`${Math.max(len - 1.5, 0.5)} ${c}`}
              strokeDashoffset={-offset}
              transform="rotate(-90 90 90)"
            >
              <title>{`${d.category}: ${money(d.total)}`}</title>
            </circle>
          );
          offset += len;
          return el;
        })}
        <text x="90" y="84" textAnchor="middle" className="donut-label">gasto</text>
        <text x="90" y="106" textAnchor="middle" className="donut-value">{money(total).replace(",00", "")}</text>
      </svg>
      <ul className="legend">
        {data.slice(0, 8).map((d) => (
          <li key={d.category}>
            <span className="dot" style={{ background: COLORS[d.category] ?? "#888" }} />
            <a href={`/transacoes?cat=${encodeURIComponent(d.category)}`}>{d.category}</a>
            <span className="legend-value">{money(d.total)}</span>
            <span className="muted small">{Math.round((d.total / total) * 100)}%</span>
          </li>
        ))}
      </ul>
    </div>
  );
}

export function MonthBars({ data, active }: { data: { month: string; spent: number; income: number }[]; active: string }) {
  const max = Math.max(1, ...data.flatMap((d) => [d.spent, d.income]));
  const w = 320;
  const h = 150;
  const slot = w / data.length;
  const bw = Math.min(16, slot / 3);
  return (
    <svg viewBox={`0 0 ${w} ${h + 24}`} className="bars" role="img" aria-label="Entradas e gastos por mês">
      <line x1="0" x2={w} y1={h} y2={h} stroke="var(--line)" />
      {data.map((d, i) => {
        const x = i * slot + slot / 2;
        const hi = (d.income / max) * (h - 8);
        const hs = (d.spent / max) * (h - 8);
        const isActive = d.month === active;
        return (
          <a key={d.month} href={`/?mes=${d.month}`}>
            <rect x={x - bw - 2} y={h - hi} width={bw} height={hi} rx="3" fill="var(--income)" opacity={isActive ? 1 : 0.55}>
              <title>{`Entradas ${monthLabel(d.month)}: ${money(d.income)}`}</title>
            </rect>
            <rect x={x + 2} y={h - hs} width={bw} height={hs} rx="3" fill="var(--spend)" opacity={isActive ? 1 : 0.55}>
              <title>{`Gastos ${monthLabel(d.month)}: ${money(d.spent)}`}</title>
            </rect>
            <text x={x} y={h + 16} textAnchor="middle" className={isActive ? "bar-label active" : "bar-label"}>
              {monthLabel(d.month)}
            </text>
          </a>
        );
      })}
    </svg>
  );
}
