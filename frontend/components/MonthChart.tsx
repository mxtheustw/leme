"use client";
import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { compactMoney, money, monthLabel, monthLong } from "@/lib/format";

type MonthPoint = { month: string; spent: number; income: number };

const PAD_LEFT = 44;
const PAD_BOTTOM = 26;
const PAD_TOP = 8;

/** Arredonda o topo do eixo para um valor "bonito" (1, 2, 2,5 ou 5 × 10^n). */
function niceMax(v: number) {
  if (v <= 0) return 100;
  const exp = Math.pow(10, Math.floor(Math.log10(v)));
  const f = v / exp;
  const nice = f <= 1 ? 1 : f <= 2 ? 2 : f <= 2.5 ? 2.5 : f <= 5 ? 5 : 10;
  return nice * exp;
}

/** Retângulo com só os cantos de cima arredondados (a base fica presa no eixo). */
function topRounded(x: number, y: number, w: number, h: number, r: number) {
  if (h <= 0) return "";
  const rr = Math.min(r, w / 2, h);
  return `M${x},${y + h}V${y + rr}Q${x},${y} ${x + rr},${y}H${x + w - rr}Q${x + w},${y} ${x + w},${y + rr}V${y + h}Z`;
}

/** Entradas × gastos dos últimos meses, com tooltip ao passar o mouse ou tocar. */
export function MonthChart({ data, active }: { data: MonthPoint[]; active: string }) {
  const [hover, setHover] = useState<number | null>(null);
  // O SVG é desenhado na largura real do cartão (em px), para o texto não encolher no celular.
  const box = useRef<HTMLDivElement>(null);
  const [W, setW] = useState(560);
  useEffect(() => {
    const el = box.current;
    if (!el) return;
    const ro = new ResizeObserver(([e]) => setW(Math.max(260, Math.round(e.contentRect.width))));
    ro.observe(el);
    return () => ro.disconnect();
  }, []);
  const H = W > 480 ? 260 : 210;
  const max = niceMax(Math.max(1, ...data.flatMap((d) => [d.spent, d.income])));
  const plotW = W - PAD_LEFT;
  const plotH = H - PAD_BOTTOM - PAD_TOP;
  const slot = plotW / data.length;
  const bw = Math.min(22, slot / 3.2);
  const y = (v: number) => PAD_TOP + plotH - (v / max) * plotH;
  const ticks = [0, max / 2, max];
  const h = hover !== null ? data[hover] : null;

  return (
    <div className="mchart" ref={box} onMouseLeave={() => setHover(null)}>
      <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label="Entradas e gastos por mês">
        {ticks.map((t) => (
          <g key={t}>
            <line x1={PAD_LEFT} x2={W} y1={y(t)} y2={y(t)} stroke={t === 0 ? "var(--chart-axis)" : "var(--chart-grid)"} />
            <text x={PAD_LEFT - 8} y={y(t) + 3} textAnchor="end" className="ytick">{compactMoney(t)}</text>
          </g>
        ))}
        {data.map((d, i) => {
          const cx = PAD_LEFT + i * slot + slot / 2;
          const isActive = d.month === active;
          const dim = hover !== null ? hover !== i : !isActive;
          return (
            <Link
              key={d.month}
              href={`/?mes=${d.month}`}
              className={hover === i ? "slot hover" : "slot"}
              aria-label={`${monthLong(d.month)}: entradas ${money(d.income)}, gastos ${money(d.spent)}`}
              onMouseEnter={() => setHover(i)}
              onFocus={() => setHover(i)}
              onTouchStart={() => setHover(i)}
            >
              <rect className="hit" x={cx - slot / 2 + 2} y={PAD_TOP} width={slot - 4} height={plotH} rx="10" />
              <path d={topRounded(cx - bw - 1, y(d.income), bw, y(0) - y(d.income), 4)} fill="var(--series-income)" opacity={dim ? 0.45 : 1} />
              <path d={topRounded(cx + 1, y(d.spent), bw, y(0) - y(d.spent), 4)} fill="var(--series-spend)" opacity={dim ? 0.45 : 1} />
              <text x={cx} y={H - 6} textAnchor="middle" className={isActive ? "tick active" : "tick"}>
                {monthLabel(d.month).split("/")[0]}
              </text>
            </Link>
          );
        })}
      </svg>
      {h && hover !== null && (
        <div
          className="tooltip"
          style={{
            // Mantém o tooltip dentro do cartão nas barras das pontas
            left: `${Math.min(Math.max(((PAD_LEFT + hover * slot + slot / 2) / W) * 100, 18), 82)}%`,
            top: `${(y(Math.max(h.income, h.spent)) / H) * 100}%`,
          }}
        >
          <div className="t">{monthLong(h.month)}</div>
          <div className="r"><span><i className="key" style={{ background: "var(--series-income)" }} />Entradas</span><b className="num">{money(h.income)}</b></div>
          <div className="r"><span><i className="key" style={{ background: "var(--series-spend)" }} />Gastos</span><b className="num">{money(h.spent)}</b></div>
          <div className="r net"><span>Sobrou</span><b className={`num ${h.income - h.spent >= 0 ? "pos" : "neg"}`}>{money(h.income - h.spent)}</b></div>
        </div>
      )}
    </div>
  );
}
