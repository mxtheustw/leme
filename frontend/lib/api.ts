// Acesso à API Java, sempre do lado do servidor do Next (Server Components, Server Actions e Route Handlers).
// O navegador só conhece o Next: o cookie de sessão é repassado para a API a cada chamada.
import { randomUUID } from "node:crypto";
import { cookies } from "next/headers";
import { redirect } from "next/navigation";

export const API_URL = process.env.API_URL ?? "http://localhost:8080";
export const SESSION_COOKIE = "LEME_SESSION";
const SESSION_MAX_AGE = 60 * 60 * 24 * 30; // mesmo timeout da sessão na API (30 dias)

/** Erro devolvido pela API no formato Problem Details (RFC 9457). */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly title: string,
    detail: string,
    readonly errors: Record<string, string> = {},
  ) {
    super(detail);
  }
}

/**
 * CSRF: a API compara o cookie XSRF-TOKEN com o header X-XSRF-TOKEN (double-submit).
 * Quem chama aqui é o servidor do Next, não o navegador, então ele gera um valor novo
 * e manda nos dois. Os formulários continuam protegidos: o Next confere a origem de toda Server Action.
 */
function headers(session: string | undefined, json: boolean): HeadersInit {
  const csrf = randomUUID();
  const cookie = [session ? `${SESSION_COOKIE}=${session}` : null, `XSRF-TOKEN=${csrf}`].filter(Boolean).join("; ");
  return {
    Accept: "application/json",
    Cookie: cookie,
    "X-XSRF-TOKEN": csrf,
    ...(json ? { "Content-Type": "application/json" } : {}),
  };
}

async function toError(res: Response): Promise<ApiError> {
  try {
    const p = await res.json();
    return new ApiError(res.status, p.title ?? res.statusText, p.detail ?? "Erro inesperado.", p.errors ?? {});
  } catch {
    return new ApiError(res.status, res.statusText, `A API respondeu ${res.status}.`);
  }
}

export async function request(path: string, init: { method?: string; body?: unknown } = {}): Promise<Response> {
  const session = (await cookies()).get(SESSION_COOKIE)?.value;
  return fetch(API_URL + path, {
    method: init.method ?? "GET",
    headers: headers(session, init.body !== undefined),
    body: init.body === undefined ? undefined : JSON.stringify(init.body),
    cache: "no-store",
  });
}

/** Chamada autenticada. Sessão expirada ou ausente leva para o login. */
export async function api<T>(path: string, init: { method?: string; body?: unknown } = {}): Promise<T> {
  const res = await request(path, init);
  if (res.status === 401) redirect("/login");
  if (!res.ok) throw await toError(res);
  return (res.status === 204 ? undefined : await res.json()) as T;
}

/** Igual a api(), mas devolve null em vez de redirecionar quando não há sessão. */
export async function apiOrNull<T>(path: string): Promise<T | null> {
  const res = await request(path);
  if (res.status === 401) return null;
  if (!res.ok) throw await toError(res);
  return (await res.json()) as T;
}

/** Faz login na API e guarda o cookie de sessão que ela criou, agora no domínio do Next. */
export async function loginToApi(email: string, password: string): Promise<boolean> {
  const res = await fetch(API_URL + "/api/auth/login", {
    method: "POST",
    headers: headers(undefined, true),
    body: JSON.stringify({ email, password }),
    cache: "no-store",
  });
  if (res.status === 401 || res.status === 400) return false;
  if (!res.ok) throw await toError(res);
  await keepSession(res);
  return true;
}

/** "Entrar como demonstração": a API cria a sessão da conta fictícia. Devolve false se a demo estiver desligada. */
export async function loginDemoToApi(): Promise<boolean> {
  const res = await fetch(API_URL + "/api/auth/demo", { method: "POST", headers: headers(undefined, false), cache: "no-store" });
  if (res.status === 404) return false;
  if (!res.ok) throw await toError(res);
  await keepSession(res);
  return true;
}

/** Copia o cookie de sessão que a API criou para o domínio do Next. */
async function keepSession(res: Response) {
  const session = res.headers
    .getSetCookie()
    .map((c) => c.split(";")[0])
    .find((c) => c.startsWith(`${SESSION_COOKIE}=`))
    ?.slice(SESSION_COOKIE.length + 1);
  if (!session) throw new Error("A API não devolveu o cookie de sessão.");

  (await cookies()).set(SESSION_COOKIE, session, {
    httpOnly: true,
    secure: process.env.NODE_ENV === "production",
    sameSite: "lax",
    path: "/",
    maxAge: SESSION_MAX_AGE,
  });
}

/** Encerra a sessão na API (se ainda existir) e apaga o cookie do navegador. */
export async function logoutFromApi() {
  await request("/api/auth/logout", { method: "POST" }).catch(() => undefined);
  (await cookies()).delete(SESSION_COOKIE);
}
