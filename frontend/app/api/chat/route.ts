// O componente de chat (no navegador) chama esta rota; ela repassa a conversa para a API Java com a sessão.
import { request } from "@/lib/api";

export const dynamic = "force-dynamic";
// Uma pergunta pode exigir várias consultas ao Claude: dá até 60 s antes de a hospedagem cortar.
export const maxDuration = 60;

export async function POST(req: Request) {
  let body: unknown;
  try {
    body = await req.json();
  } catch {
    return Response.json({ error: "JSON inválido" }, { status: 400 });
  }
  const res = await request("/api/chat", { method: "POST", body });
  if (res.status === 401) return Response.json({ error: "Sua sessão expirou. Entre de novo." }, { status: 401 });
  const data = await res.json().catch(() => ({}));
  // Sucesso: {reply}. Erro: Problem Details da API, cujo "detail" já vem em português.
  return Response.json(res.ok ? data : { error: data.detail ?? "O assistente não respondeu." }, { status: res.status });
}
