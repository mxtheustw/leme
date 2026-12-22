"use client";
import { useEffect, useState } from "react";
import { money, moneyParts, monthLabel } from "@/lib/format";
import { Icon } from "./Icon";

type Props = {
  dateLine: [string, string];
  cash: number;
  accountsLabel: string;
  income: number;
  spent: number;
  changePercent: number | null;
  months: { month: string; spent: number; income: number }[];
};

const HIDE_KEY = "leme-hide-values";

/** Conta de 0 até o valor em ~0,9s (easing suave). Respeita "reduzir movimento". */
function useCountUp(target: number) {
  const [value, setValue] = useState(target);
  useEffect(() => {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    let frame = 0;
    const start = performance.now();
    const tick = (now: number) => {
      const t = Math.min((now - start) / 900, 1);
      setValue(target * (1 - Math.pow(1 - t, 3)));
      if (t < 1) frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [target]);
  return value;
}

/** Linha da sobra mensal (entradas − gastos) com brilho, no estilo da referência. */
function Sparkline({ months }: { months: Props["months"] }) {
  const W = 240;
  const H = 76;
  const values = months.map((m) => m.income - m.spent);
  if (values.length < 2) return null;
  const min = Math.min(...values, 0);
  const max = Math.max(...values, 1);
  const x = (i: number) => 6 + (i / (values.length - 1)) * (W - 12);
  const y = (v: number) => 8 + (1 - (v - min) / (max - min || 1)) * (H - 16);
  const line = values.map((v, i) => `${i ? "L" : "M"}${x(i).toFixed(1)},${y(v).toFixed(1)}`).join("");
  const area = `${line}L${x(values.length - 1)},${H}L${x(0)},${H}Z`;
  const label = months.map((m, i) => `${monthLabel(m.month)}: ${money(values[i])}`).join(", ");
  return (
    <svg className="spark" viewBox={`0 0 ${W} ${H}`} role="img" aria-label={`Sobra por mês: ${label}`}>
      <defs>
        <linearGradient id="spark-fill" x1="0" x2="0" y1="0" y2="1">
          <stop offset="0" stopColor="#121410" stopOpacity="0.16" />
          <stop offset="1" stopColor="#121410" stopOpacity="0" />
        </linearGradient>
        <filter id="spark-glow" x="-20%" y="-50%" width="140%" height="200%">
          <feGaussianBlur stdDeviation="3" result="b" />
          <feMerge><feMergeNode in="b" /><feMergeNode in="SourceGraphic" /></feMerge>
        </filter>
      </defs>
      {min < 0 && <line x1="0" x2={W} y1={y(0)} y2={y(0)} stroke="rgba(18,20,16,0.25)" strokeDasharray="3 4" />}
      <path d={area} fill="url(#spark-fill)" className="spark-area" />
      <path d={line} fill="none" stroke="#121410" strokeWidth="2" strokeLinejoin="round" strokeLinecap="round" className="spark-line" pathLength={1} />
      {values.map((v, i) => (
        <circle key={i} cx={x(i)} cy={y(v)} r={i === values.length - 1 ? 4 : 2.6} fill={i === values.length - 1 ? "#ffffff" : "#121410"} stroke={i === values.length - 1 ? "#121410" : "none"} strokeWidth={2} className="spark-dot" style={{ animationDelay: `${0.5 + i * 0.08}s` }}>
          <title>{`${monthLabel(months[i].month)}: sobra de ${money(v)}`}</title>
        </circle>
      ))}
    </svg>
  );
}

export function BalanceCard({ dateLine, cash, accountsLabel, income, spent, changePercent: delta, months }: Props) {
  const [hidden, setHidden] = useState(false);
  useEffect(() => setHidden(localStorage.getItem(HIDE_KEY) === "1"), []);
  const animated = useCountUp(cash);
  const parts = moneyParts(animated);
  const net = income - spent;
  const mask = (text: string) => (hidden ? "R$ ••••" : text);

  function toggle() {
    const next = !hidden;
    setHidden(next);
    localStorage.setItem(HIDE_KEY, next ? "1" : "0");
  }

  return (
    <section className="hero" aria-label="Resumo">
      <div className="date-line"><span>{dateLine[0]}</span><span>{dateLine[1]}</span></div>
      <div className="hero-top">
        <div style={{ minWidth: 0 }}>
          <div className="hero-label">
            Saldo em conta{accountsLabel}
            <button type="button" className="eye" onClick={toggle} aria-pressed={hidden} aria-label={hidden ? "Mostrar valores" : "Esconder valores"}>
              <Icon name={hidden ? "eyeOff" : "eye"} size={15} />
            </button>
          </div>
          <div className={hidden ? "hero-value num masked" : "hero-value num"}>
            {hidden ? "R$ ••••••" : <>{parts.main}<span className="cents">{parts.cents}</span></>}
          </div>
          <div className="row wrap" style={{ gap: 8 }}>
            <span className={net >= 0 ? "delta down" : "delta up"}>
              <Icon name={net >= 0 ? "arrowUp" : "arrowDown"} size={12} strokeWidth={2.6} />
              {mask(money(Math.abs(net)))} {net >= 0 ? "sobrando" : "faltando"} este mês
            </span>
            {delta !== null && (
              <span className="faint small" title="Comparado ao mesmo período do mês anterior">
                gastos {Math.abs(Math.round(delta))}% {delta > 0 ? "acima" : "abaixo"} do mês passado
              </span>
            )}
          </div>
        </div>
        <div className="spark-wrap">
          <Sparkline months={months} />
          <span className="tiny faint">sobra por mês</span>
        </div>
      </div>
      <div className="hero-split" style={{ gridTemplateColumns: "repeat(2, minmax(0, 1fr))" }}>
        <div className="hero-pill">
          <div className="k"><i className="key" style={{ background: "var(--series-income)" }} />Entradas</div>
          <div className="v num">{mask(money(income))}</div>
        </div>
        <div className="hero-pill">
          <div className="k"><i className="key" style={{ background: "var(--series-spend)" }} />Gastos</div>
          <div className="v num">{mask(money(spent))}</div>
        </div>
      </div>
    </section>
  );
}
