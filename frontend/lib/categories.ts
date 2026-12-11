export const CATEGORIES = [
  "Alimentação",
  "Mercado",
  "Transporte",
  "Moradia",
  "Contas e serviços",
  "Assinaturas",
  "Saúde",
  "Educação",
  "Lazer",
  "Compras",
  "Viagem",
  "Cuidados pessoais",
  "Pets",
  "Impostos e taxas",
  "Salário",
  "Outras receitas",
  "Investimentos",
  "Transferências",
  "Pagamento de fatura",
  "Outros",
] as const;

export type Category = (typeof CATEGORIES)[number];

// Não contam como "gasto" nem como "receita" de verdade (dinheiro só mudou de lugar)
export const NEUTRAL = new Set<string>(["Investimentos", "Transferências", "Pagamento de fatura"]);
export const INCOME = new Set<string>(["Salário", "Outras receitas"]);

export const COLORS: Record<string, string> = {
  "Alimentação": "#f97316",
  "Mercado": "#84cc16",
  "Transporte": "#0ea5e9",
  "Moradia": "#8b5cf6",
  "Contas e serviços": "#6366f1",
  "Assinaturas": "#ec4899",
  "Saúde": "#14b8a6",
  "Educação": "#eab308",
  "Lazer": "#f43f5e",
  "Compras": "#a855f7",
  "Viagem": "#06b6d4",
  "Cuidados pessoais": "#d946ef",
  "Pets": "#a16207",
  "Impostos e taxas": "#64748b",
  "Salário": "#22c55e",
  "Outras receitas": "#10b981",
  "Investimentos": "#3b82f6",
  "Transferências": "#94a3b8",
  "Pagamento de fatura": "#9ca3af",
  "Outros": "#78716c",
};

export function isCategory(x: unknown): x is Category {
  return typeof x === "string" && (CATEGORIES as readonly string[]).includes(x);
}

// Tradução aproximada das categorias que a Pluggy já devolve (em inglês).
// Usada só quando a IA não está disponível.
const PLUGGY_MAP: [RegExp, Category][] = [
  [/credit card payment|card payment/i, "Pagamento de fatura"],
  [/investment|fixed income|variable income|pension|savings/i, "Investimentos"],
  [/transfer|pix|ted|doc|same person/i, "Transferências"],
  [/salary|wage|payroll/i, "Salário"],
  [/income|refund|cashback|interest/i, "Outras receitas"],
  [/supermarket|groceries/i, "Mercado"],
  [/food|restaurant|delivery|eating/i, "Alimentação"],
  [/taxi|ride|transport|gas station|fuel|parking|toll|vehicle|automotive/i, "Transporte"],
  [/rent|housing|condominium|mortgage/i, "Moradia"],
  [/electricity|water|internet|telecom|phone|utilities|services/i, "Contas e serviços"],
  [/streaming|subscription|digital services|software/i, "Assinaturas"],
  [/health|pharmacy|hospital|clinic|dentist|insurance/i, "Saúde"],
  [/education|school|course|book/i, "Educação"],
  [/leisure|entertainment|games|sports|tickets|gym/i, "Lazer"],
  [/travel|airline|hotel|accommodation|tourism/i, "Viagem"],
  [/pet/i, "Pets"],
  [/beauty|personal care/i, "Cuidados pessoais"],
  [/tax|fee|tariff|bank fees|iof/i, "Impostos e taxas"],
  [/shopping|clothing|electronics|online|store|retail/i, "Compras"],
];

export function fromPluggy(pluggyCategory: string | null | undefined, amount: number): Category {
  if (pluggyCategory) {
    for (const [re, cat] of PLUGGY_MAP) if (re.test(pluggyCategory)) return cat;
  }
  return amount > 0 ? "Outras receitas" : "Outros";
}

// Chave usada para "lembrar" a categoria de um estabelecimento e para achar assinaturas
export function descriptionKey(description: string): string {
  return description
    .toLowerCase()
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .replace(/\b(parc(ela)?|pag(to|amento)?|compra|debito|credito|pix|ted|doc|cartao)\b/g, " ")
    .replace(/\d{1,2}\/\d{1,2}(\/\d{2,4})?/g, " ")
    .replace(/[0-9]+/g, " ")
    .replace(/[^a-z ]+/g, " ")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, 40);
}
