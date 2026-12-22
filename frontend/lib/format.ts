const brl = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });

export function money(n: number) {
  return brl.format(n);
}

export function dateBR(d: string | Date) {
  const iso = typeof d === "string" ? d.slice(0, 10) : d.toISOString().slice(0, 10);
  const [y, m, day] = iso.split("-");
  return `${day}/${m}/${y}`;
}

const MONTHS = ["jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez"];

export function monthLabel(ym: string) {
  const [y, m] = ym.split("-").map(Number);
  return `${MONTHS[m - 1]}/${String(y).slice(2)}`;
}

/** "2026-12" + 1 mês = "2027-01" */
export function addMonths(ym: string, months: number) {
  const [y, m] = ym.split("-").map(Number);
  const d = new Date(Date.UTC(y, m - 1 + months, 1));
  return d.toISOString().slice(0, 7);
}

const MONTHS_LONG = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];

/** "2026-12" → "dezembro 2026" */
export function monthLong(ym: string) {
  const [y, m] = ym.split("-").map(Number);
  return `${MONTHS_LONG[m - 1]} ${y}`;
}

/** Separa "R$ 1.234,56" em "R$ 1.234" e ",56" para destacar a parte inteira. */
export function moneyParts(n: number) {
  const full = brl.format(n);
  const i = full.lastIndexOf(",");
  return i < 0 ? { main: full, cents: "" } : { main: full.slice(0, i), cents: full.slice(i) };
}

/** Valor curto para eixos: 1.250 → "1,3 mil" */
export function compactMoney(n: number) {
  if (Math.abs(n) >= 1000) return `${(n / 1000).toLocaleString("pt-BR", { maximumFractionDigits: 1 })} mil`;
  return Math.round(n).toLocaleString("pt-BR");
}

/** "2026-12-17" → "qua, 17 dez" */
export function dayLabel(iso: string) {
  const d = new Date(`${iso.slice(0, 10)}T12:00:00Z`);
  return new Intl.DateTimeFormat("pt-BR", { weekday: "short", day: "2-digit", month: "short", timeZone: "UTC" })
    .format(d)
    .replace(/\./g, "");
}
