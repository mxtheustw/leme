// Lógica "inteligente" sem IA: assinaturas recorrentes e alertas.
// Funções puras (sem banco), fáceis de testar.
import { NEUTRAL, INCOME, descriptionKey } from "./categories";
import { addDays, money, monthStart } from "./format";

export type Tx = {
  id: string;
  date: string; // YYYY-MM-DD
  description: string;
  amount: number; // negativo = saída
  category: string | null;
};

export type Subscription = {
  key: string;
  name: string;
  category: string | null;
  amount: number; // valor positivo da última cobrança
  previousAmount: number | null;
  count: number;
  firstDate: string;
  lastDate: string;
  nextDate: string;
  active: boolean;
};

export type AlertDraft = { key: string; kind: string; title: string; body: string };

const DAY = 86_400_000;
const days = (a: string, b: string) => Math.round((Date.parse(b) - Date.parse(a)) / DAY);
const median = (xs: number[]) => {
  if (!xs.length) return 0;
  const s = [...xs].sort((a, b) => a - b);
  const m = Math.floor(s.length / 2);
  return s.length % 2 ? s[m] : (s[m - 1] + s[m]) / 2;
};

const INSTALLMENT = /(\b\d{1,2}\s?\/\s?\d{1,2}\b)|parc/i;

export function isSpending(t: Tx) {
  return t.amount < 0 && !NEUTRAL.has(t.category ?? "") && !INCOME.has(t.category ?? "");
}

function pretty(desc: string) {
  return desc
    .replace(/\b\d{3,}\b/g, " ")
    .replace(/\s+/g, " ")
    .trim()
    .toLowerCase()
    .replace(/(^|\s)\S/g, (c) => c.toUpperCase());
}

export function detectSubscriptions(txs: Tx[], today: string): Subscription[] {
  const groups = new Map<string, Tx[]>();
  for (const t of txs) {
    if (!isSpending(t) || INSTALLMENT.test(t.description)) continue;
    const key = descriptionKey(t.description);
    if (key.length < 3) continue;
    const list = groups.get(key) ?? [];
    list.push(t);
    groups.set(key, list);
  }

  const subs: Subscription[] = [];
  for (const [key, list] of groups) {
    list.sort((a, b) => a.date.localeCompare(b.date));
    // Uma cobrança por mês: se houver várias no mesmo mês, não é assinatura típica
    const byMonth = new Map<string, Tx>();
    let multiplePerMonth = 0;
    for (const t of list) {
      const ym = t.date.slice(0, 7);
      if (byMonth.has(ym)) multiplePerMonth++;
      byMonth.set(ym, t);
    }
    if (multiplePerMonth > 1) continue;
    const occ = [...byMonth.values()];
    if (occ.length < 2) continue;

    const intervals = occ.slice(1).map((t, i) => days(occ[i].date, t.date));
    const mi = median(intervals);
    if (mi < 25 || mi > 35) continue;

    const amounts = occ.map((t) => Math.abs(t.amount));
    const recent = amounts.slice(-4);
    const ma = median(recent);
    if (recent.some((a) => Math.abs(a - ma) / ma > 0.25)) continue;

    const last = occ[occ.length - 1];
    subs.push({
      key,
      name: pretty(last.description),
      category: last.category,
      amount: Math.abs(last.amount),
      previousAmount: occ.length > 1 ? Math.abs(occ[occ.length - 2].amount) : null,
      count: occ.length,
      firstDate: occ[0].date,
      lastDate: last.date,
      nextDate: addDays(last.date, Math.round(mi)),
      active: days(last.date, today) <= 45,
    });
  }
  return subs.sort((a, b) => b.amount - a.amount);
}

export function buildAlerts(txs: Tx[], subs: Subscription[], today: string): AlertDraft[] {
  const alerts: AlertDraft[] = [];
  const spending = txs.filter(isSpending);

  // 1. Assinatura nova e 2. aumento de preço
  for (const s of subs) {
    if (!s.active) continue;
    if (s.count === 2 && days(s.firstDate, today) <= 70) {
      alerts.push({
        key: `sub:${s.key}`,
        kind: "assinatura",
        title: `Nova cobrança recorrente: ${s.name}`,
        body: `Apareceu nos últimos 2 meses, cerca de ${money(s.amount)} por mês. Próxima prevista por volta de ${s.nextDate.split("-").reverse().join("/")}.`,
      });
    }
    if (s.previousAmount && s.amount > s.previousAmount * 1.05 + 0.5 && days(s.lastDate, today) <= 30) {
      alerts.push({
        key: `price:${s.key}:${s.lastDate}`,
        kind: "aumento",
        title: `${s.name} ficou mais cara`,
        body: `Passou de ${money(s.previousAmount)} para ${money(s.amount)} (+${Math.round((s.amount / s.previousAmount - 1) * 100)}%).`,
      });
    }
  }

  // 3. Gasto fora do padrão na última semana
  const since180 = addDays(today, -180);
  for (const t of spending) {
    if (days(t.date, today) > 7) continue;
    const base = spending
      .filter((o) => o.id !== t.id && o.category === t.category && o.date >= since180)
      .map((o) => Math.abs(o.amount));
    const abs = Math.abs(t.amount);
    const unusual = base.length >= 5 ? abs > Math.max(3 * median(base), 150) : abs > 1000;
    if (unusual) {
      alerts.push({
        key: `big:${t.id}`,
        kind: "gasto_alto",
        title: `Gasto acima do normal: ${money(abs)}`,
        body: `${pretty(t.description)} em ${t.date.split("-").reverse().join("/")}${base.length >= 5 ? `, bem acima do seu típico em ${t.category} (${money(median(base))})` : ""}.`,
      });
    }
  }

  // 4. Possível cobrança duplicada: mesmo valor, mesmo lugar, mesmo dia,
  // ignorando lugares onde você compra com muita frequência (ex.: delivery diário)
  const recent = spending.filter((t) => days(t.date, today) <= 10);
  const freq = new Map<string, number>();
  for (const t of spending) {
    if (days(t.date, today) > 30) continue;
    const k = descriptionKey(t.description);
    freq.set(k, (freq.get(k) ?? 0) + 1);
  }
  for (let i = 0; i < recent.length; i++) {
    for (let j = i + 1; j < recent.length; j++) {
      const a = recent[i];
      const b = recent[j];
      if (
        a.amount === b.amount &&
        a.date === b.date &&
        descriptionKey(a.description) === descriptionKey(b.description) &&
        (freq.get(descriptionKey(a.description)) ?? 0) <= 4 &&
        Math.abs(a.amount) >= 20
      ) {
        const ids = [a.id, b.id].sort().join(":");
        alerts.push({
          key: `dup:${ids}`,
          kind: "duplicada",
          title: `Possível cobrança duplicada: ${pretty(a.description)}`,
          body: `Duas cobranças de ${money(Math.abs(a.amount))} no mesmo dia. Vale conferir.`,
        });
      }
    }
  }

  // 5. Categoria estourando a média dos últimos 3 meses
  const dayOfMonth = Number(today.slice(8, 10));
  if (dayOfMonth >= 10) {
    const curStart = monthStart(today);
    const prevStart = monthStart(today, -3);
    const cur = new Map<string, number>();
    const prev = new Map<string, number>();
    for (const t of spending) {
      const cat = t.category ?? "Outros";
      if (t.date >= curStart) cur.set(cat, (cur.get(cat) ?? 0) + Math.abs(t.amount));
      else if (t.date >= prevStart) prev.set(cat, (prev.get(cat) ?? 0) + Math.abs(t.amount));
    }
    for (const [cat, value] of cur) {
      const avg = (prev.get(cat) ?? 0) / 3;
      if (avg > 0 && value > avg * 1.3 && value - avg > 100) {
        alerts.push({
          key: `cat:${cat}:${curStart.slice(0, 7)}`,
          kind: "categoria",
          title: `${cat} acima do normal este mês`,
          body: `Você já gastou ${money(value)} em ${cat}, contra uma média de ${money(avg)} nos últimos 3 meses.`,
        });
      }
    }
  }

  return alerts;
}
