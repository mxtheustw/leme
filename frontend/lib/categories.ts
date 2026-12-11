// Mesma lista de br.com.leme.transaction.Categories, usada nos filtros e no seletor de categoria.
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
