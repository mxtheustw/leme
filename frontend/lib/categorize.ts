import { sql } from "./db";
import { callClaude, textOf } from "./claude";
import { CATEGORIES, descriptionKey, fromPluggy, isCategory } from "./categories";

type Pending = { id: string; description: string; amount: number; merchant: string | null; pluggy_category: string | null };

// Categoriza transações sem categoria: primeiro pelas suas regras, depois com a IA,
// e por último pela categoria da própria Pluggy.
export async function categorizePending(userId: number) {
  const pending = await sql<Pending[]>`
    SELECT id, description, amount, merchant, pluggy_category
    FROM transactions WHERE user_id = ${userId} AND category IS NULL
    ORDER BY date DESC LIMIT 2000`;
  if (!pending.length) return 0;

  const rules = await sql<{ key: string; category: string }[]>`SELECT key, category FROM rules WHERE user_id = ${userId}`;
  const ruleMap = new Map(rules.map((r) => [r.key, r.category]));

  const result = new Map<string, { category: string; source: string }>();
  const forAI: Pending[] = [];
  for (const t of pending) {
    const rule = ruleMap.get(descriptionKey(t.description));
    if (rule) result.set(t.id, { category: rule, source: "rule" });
    else forAI.push(t);
  }

  if (process.env.ANTHROPIC_API_KEY && forAI.length) {
    const batches: Pending[][] = [];
    for (let i = 0; i < forAI.length; i += 120) batches.push(forAI.slice(i, i + 120));
    // Até 3 lotes em paralelo
    for (let i = 0; i < batches.length; i += 3) {
      await Promise.all(
        batches.slice(i, i + 3).map(async (batch) => {
          try {
            const map = await aiBatch(batch);
            for (const [id, cat] of Object.entries(map)) if (isCategory(cat)) result.set(id, { category: cat, source: "ai" });
          } catch (e) {
            console.error("Categorização com IA falhou:", (e as Error).message);
          }
        }),
      );
    }
  }

  for (const t of pending) {
    if (!result.has(t.id)) result.set(t.id, { category: fromPluggy(t.pluggy_category, t.amount), source: "pluggy" });
  }

  const rows = [...result.entries()].map(([id, r]) => ({ id, category: r.category, source: r.source }));
  for (let i = 0; i < rows.length; i += 500) {
    const chunk = rows.slice(i, i + 500);
    await sql`
      UPDATE transactions AS t SET category = v.category, category_source = v.source
      FROM (VALUES ${sql(chunk.map((r) => [r.id, r.category, r.source]))}) AS v(id, category, source)
      WHERE t.id = v.id AND t.user_id = ${userId}`;
  }
  return rows.length;
}

async function aiBatch(batch: Pending[]): Promise<Record<string, string>> {
  const lines = batch.map((t) =>
    JSON.stringify({
      id: t.id,
      desc: t.description,
      loja: t.merchant ?? undefined,
      valor: t.amount,
      pluggy: t.pluggy_category ?? undefined,
    }),
  );
  const res = await callClaude({
    model: process.env.ANTHROPIC_FAST_MODEL ?? "claude-haiku-5-5",
    maxTokens: 8000,
    system:
      "Você classifica transações bancárias brasileiras. Valor negativo é saída, positivo é entrada. " +
      `Use exatamente uma destas categorias: ${CATEGORIES.join(", ")}. ` +
      "Pagamento de fatura de cartão é 'Pagamento de fatura'. Pix ou TED entre contas da mesma pessoa, ou para pessoas físicas sem contexto, é 'Transferências'. " +
      "Aplicações e resgates são 'Investimentos'. Streaming, apps e mensalidades digitais são 'Assinaturas'. " +
      'Responda SOMENTE com um objeto JSON no formato {"<id>": "<categoria>"}, sem texto antes ou depois.',
    messages: [{ role: "user", content: lines.join("\n") }],
  });
  const text = textOf(res);
  const start = text.indexOf("{");
  const end = text.lastIndexOf("}");
  if (start < 0 || end < 0) return {};
  return JSON.parse(text.slice(start, end + 1)) as Record<string, string>;
}
