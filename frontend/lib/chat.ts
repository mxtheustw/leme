import { sql } from "./db";
import { callClaude, textOf, type ContentBlock, type Message, type Tool } from "./claude";
import { CATEGORIES } from "./categories";
import { detectSubscriptions } from "./insights";
import { loadTxs } from "./sync";
import { todayISO } from "./format";

const TOOLS: Tool[] = [
  {
    name: "buscar_transacoes",
    description:
      "Busca transações do usuário. Valores negativos são saídas. Retorna até 'limite' itens, mais a soma e a contagem de TODAS as que batem com o filtro.",
    input_schema: {
      type: "object",
      properties: {
        de: { type: "string", description: "Data inicial YYYY-MM-DD" },
        ate: { type: "string", description: "Data final YYYY-MM-DD (inclusiva)" },
        categoria: { type: "string", enum: [...CATEGORIES] },
        texto: { type: "string", description: "Trecho da descrição ou do estabelecimento (ex.: 'ifood', 'uber')" },
        tipo: { type: "string", enum: ["saida", "entrada"] },
        limite: { type: "integer", description: "Máximo de itens listados (padrão 30, máx. 100)" },
      },
    },
  },
  {
    name: "resumo",
    description:
      "Soma gastos (saídas) ou entradas agrupados por categoria, mês ou estabelecimento no período. Ignora transferências, investimentos e pagamento de fatura.",
    input_schema: {
      type: "object",
      properties: {
        de: { type: "string" },
        ate: { type: "string" },
        agrupar_por: { type: "string", enum: ["categoria", "mes", "estabelecimento"] },
        tipo: { type: "string", enum: ["saida", "entrada"], description: "Padrão: saida" },
      },
      required: ["de", "ate", "agrupar_por"],
    },
  },
  {
    name: "assinaturas",
    description: "Lista cobranças recorrentes mensais detectadas (ativas e inativas), com valor e próxima data prevista.",
    input_schema: { type: "object", properties: {} },
  },
  {
    name: "saldos",
    description: "Saldos atuais das contas e uso dos cartões de crédito.",
    input_schema: { type: "object", properties: {} },
  },
];

type Input = Record<string, unknown>;
const str = (x: unknown) => (typeof x === "string" && x ? x : null);

async function runTool(userId: number, name: string, input: Input): Promise<unknown> {
  const today = todayISO();
  if (name === "buscar_transacoes") {
    const de = str(input.de) ?? "1900-01-01";
    const ate = str(input.ate) ?? today;
    const cat = str(input.categoria);
    const texto = str(input.texto);
    const tipo = str(input.tipo);
    const limite = Math.min(Number(input.limite) || 30, 100);
    const where = () => sql`
      user_id = ${userId} AND date BETWEEN ${de} AND ${ate}
      ${cat ? sql`AND category = ${cat}` : sql``}
      ${texto ? sql`AND (description ILIKE ${"%" + texto + "%"} OR merchant ILIKE ${"%" + texto + "%"})` : sql``}
      ${tipo === "saida" ? sql`AND amount < 0` : tipo === "entrada" ? sql`AND amount > 0` : sql``}`;
    const [agg] = await sql<{ total: number; n: number }[]>`SELECT COALESCE(SUM(amount),0)::numeric AS total, COUNT(*)::int AS n FROM transactions WHERE ${where()}`;
    const items = await sql`
      SELECT date, description, merchant, amount, category FROM transactions
      WHERE ${where()} ORDER BY date DESC LIMIT ${limite}`;
    return { soma: agg.total, quantidade: agg.n, itens: items };
  }
  if (name === "resumo") {
    const de = str(input.de) ?? today;
    const ate = str(input.ate) ?? today;
    const entrada = input.tipo === "entrada";
    const key =
      input.agrupar_por === "mes"
        ? sql`to_char(date, 'YYYY-MM')`
        : input.agrupar_por === "estabelecimento"
          ? sql`COALESCE(merchant, description)`
          : sql`COALESCE(category, 'Outros')`;
    return sql`
      SELECT ${key} AS grupo, ABS(SUM(amount))::numeric AS total, COUNT(*)::int AS quantidade
      FROM transactions
      WHERE user_id = ${userId} AND date BETWEEN ${de} AND ${ate}
        AND ${entrada ? sql`amount > 0` : sql`amount < 0`}
        AND COALESCE(category, '') NOT IN ('Transferências', 'Investimentos', 'Pagamento de fatura')
      GROUP BY 1 ORDER BY 2 DESC LIMIT 40`;
  }
  if (name === "assinaturas") {
    return detectSubscriptions(await loadTxs(userId), today);
  }
  if (name === "saldos") {
    return sql`SELECT name, type, subtype, balance, credit_limit, available_credit FROM accounts WHERE user_id = ${userId}`;
  }
  throw new Error(`Ferramenta desconhecida: ${name}`);
}

export async function chat(userId: number, userName: string, history: { role: "user" | "assistant"; content: string }[]) {
  const today = todayISO();
  const system = [
    `Você é o Leme, assistente financeiro pessoal de ${userName}. Hoje é ${today} (fuso de São Paulo).`,
    "Responda em português do Brasil, de forma curta, direta e simpática, como uma conversa.",
    "Use as ferramentas para consultar os dados reais antes de afirmar qualquer número. Nunca invente valores.",
    "Formate dinheiro como R$ 1.234,56. Use listas curtas quando ajudar. Pode usar **negrito** para destacar.",
    "Ao comparar períodos, deixe claro quais datas usou. Transferências entre contas, investimentos e pagamento de fatura não são gastos.",
    "Quando fizer sentido, termine com uma sugestão prática e concreta (ex.: cancelar uma assinatura esquecida).",
  ].join("\n");

  const messages: Message[] = history.slice(-20).map((m) => ({ role: m.role, content: m.content }));

  for (let i = 0; i < 8; i++) {
    const res = await callClaude({ system, messages, tools: TOOLS, maxTokens: 2048 });
    if (res.stop_reason !== "tool_use") return textOf(res) || "Não consegui formular uma resposta. Tente perguntar de outro jeito.";
    messages.push({ role: "assistant", content: res.content });
    const results: ContentBlock[] = [];
    for (const block of res.content) {
      if (block.type !== "tool_use") continue;
      try {
        const out = await runTool(userId, block.name, block.input);
        results.push({ type: "tool_result", tool_use_id: block.id, content: JSON.stringify(out).slice(0, 60_000) });
      } catch (e) {
        results.push({ type: "tool_result", tool_use_id: block.id, content: (e as Error).message, is_error: true });
      }
    }
    messages.push({ role: "user", content: results });
  }
  return "Essa pergunta exigiu consultas demais. Pode reformular de um jeito mais específico?";
}
