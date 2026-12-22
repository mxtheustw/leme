"use server";
import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";
import { api, ApiError, loginDemoToApi, loginToApi, logoutFromApi } from "@/lib/api";
import type { SyncReport } from "@/lib/types";

const configMessage = (kind: "ok" | "erro", text: string) => `/config?${kind}=${encodeURIComponent(text.slice(0, 600))}`;

export async function login(form: FormData) {
  const email = String(form.get("email") ?? "").trim();
  const password = String(form.get("password") ?? "");
  if (!(await loginToApi(email, password))) redirect("/login?erro=1");
  redirect("/");
}

export async function loginDemo() {
  if (!(await loginDemoToApi())) redirect("/login?erro=demo");
  redirect("/");
}

export async function logout() {
  await logoutFromApi();
  redirect("/login");
}

export async function addItem(form: FormData) {
  const itemId = String(form.get("itemId") ?? "").trim();
  const label = String(form.get("label") ?? "").trim() || null;
  let target = configMessage("ok", "Conexão adicionada. Clique em Sincronizar agora.");
  try {
    await api("/api/items", { method: "POST", body: { itemId, label } });
  } catch (e) {
    // Validação, item de outro usuário ou item que a Pluggy não conhece: a API já explica em português.
    if (!(e instanceof ApiError)) throw e;
    target = configMessage("erro", Object.values(e.errors)[0] ?? e.message);
  }
  revalidatePath("/config");
  redirect(target);
}

export async function removeItem(form: FormData) {
  await api(`/api/items/${encodeURIComponent(String(form.get("itemId")))}`, { method: "DELETE" });
  revalidatePath("/", "layout");
  redirect("/config");
}

export async function syncNow(form?: FormData) {
  // O botão do Início volta para o Início; o de Ajustes volta para Ajustes.
  const base = form?.get("back") === "/" ? "/" : "/config";
  let r: SyncReport;
  try {
    r = await api<SyncReport>("/api/sync", { method: "POST" });
  } catch (e) {
    // Ex.: conta de demonstração (403). A API já explica em português.
    if (!(e instanceof ApiError)) throw e;
    redirect(`${base}?erro=${encodeURIComponent(e.message.slice(0, 600))}`);
  }
  revalidatePath("/", "layout");
  const [kind, text] = r.errors.length
    ? (["erro", `Sincronização com erros: ${r.errors.join(" | ")}`] as const)
    : (["ok", `Pronto: ${r.transactions} transações lidas, ${r.categorized} categorizadas, ${r.newAlerts} alertas novos.`] as const);
  redirect(`${base}?${kind}=${encodeURIComponent(text.slice(0, 600))}`);
}

export async function setCategory(txId: string, category: string, remember: boolean) {
  await api(`/api/transactions/${encodeURIComponent(txId)}/category`, { method: "PATCH", body: { category, remember } });
  revalidatePath("/", "layout");
}

export async function markAlertsRead() {
  await api("/api/alerts/read-all", { method: "POST" });
  revalidatePath("/", "layout");
}

export async function saveTelegram(form: FormData) {
  const chatId = String(form.get("chatId") ?? "").trim() || null;
  try {
    await api("/api/me/telegram", { method: "PUT", body: { chatId } });
  } catch (e) {
    if (!(e instanceof ApiError)) throw e;
    redirect(configMessage("erro", Object.values(e.errors)[0] ?? e.message));
  }
  redirect(configMessage("ok", "Telegram salvo."));
}
