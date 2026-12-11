// Chamada direta à API de Mensagens da Anthropic (sem SDK)
const URL_MESSAGES = "https://api.anthropic.com/v1/messages";

export type ContentBlock =
  | { type: "text"; text: string }
  | { type: "tool_use"; id: string; name: string; input: Record<string, unknown> }
  | { type: "tool_result"; tool_use_id: string; content: string; is_error?: boolean };

export type Message = { role: "user" | "assistant"; content: string | ContentBlock[] };

export type Tool = {
  name: string;
  description: string;
  input_schema: Record<string, unknown>;
};

export type ClaudeResponse = {
  content: ContentBlock[];
  stop_reason: string;
};

export async function callClaude(opts: {
  model?: string;
  system: string;
  messages: Message[];
  tools?: Tool[];
  maxTokens?: number;
}): Promise<ClaudeResponse> {
  const key = process.env.ANTHROPIC_API_KEY;
  if (!key) throw new Error("ANTHROPIC_API_KEY não configurada");
  const res = await fetch(URL_MESSAGES, {
    method: "POST",
    headers: {
      "content-type": "application/json",
      "x-api-key": key,
      "anthropic-version": "2023-06-01",
    },
    body: JSON.stringify({
      model: opts.model ?? process.env.ANTHROPIC_MODEL ?? "claude-sonnet-5-5",
      max_tokens: opts.maxTokens ?? 2048,
      system: opts.system,
      messages: opts.messages,
      ...(opts.tools ? { tools: opts.tools } : {}),
    }),
    cache: "no-store",
  });
  if (!res.ok) throw new Error(`Claude falhou (${res.status}): ${await res.text()}`);
  return (await res.json()) as ClaudeResponse;
}

export function textOf(r: ClaudeResponse) {
  return r.content
    .filter((b): b is { type: "text"; text: string } => b.type === "text")
    .map((b) => b.text)
    .join("\n")
    .trim();
}
