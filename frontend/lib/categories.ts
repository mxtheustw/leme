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

// Ícone de cada categoria. A identidade vem do ícone e do nome, não da cor:
// com 20 categorias, nenhuma paleta de cores continua distinguível (inclusive para daltônicos).
export const ICONS: Record<string, string> = {
  "Alimentação": "🍔",
  "Mercado": "🛒",
  "Transporte": "🚗",
  "Moradia": "🏠",
  "Contas e serviços": "💡",
  "Assinaturas": "📺",
  "Saúde": "💊",
  "Educação": "📚",
  "Lazer": "🎉",
  "Compras": "🛍️",
  "Viagem": "✈️",
  "Cuidados pessoais": "💇",
  "Pets": "🐾",
  "Impostos e taxas": "🧾",
  "Salário": "💰",
  "Outras receitas": "💵",
  "Investimentos": "📈",
  "Transferências": "🔁",
  "Pagamento de fatura": "💳",
  "Outros": "📦",
};

export function categoryIcon(category: string | null | undefined) {
  return ICONS[category ?? "Outros"] ?? "📦";
}

export function isCategory(x: unknown): x is Category {
  return typeof x === "string" && (CATEGORIES as readonly string[]).includes(x);
}
