import { redirect } from "next/navigation";

export const maxDuration = 60; // a API pode estar acordando (plano gratuito do Render)
import { getUser } from "@/lib/auth";
import { login } from "../actions";
import { Logo } from "@/components/Logo";
import { SubmitButton } from "@/components/SubmitButton";

export default async function LoginPage({ searchParams }: { searchParams: Promise<{ erro?: string }> }) {
  if (await getUser()) redirect("/");
  const { erro } = await searchParams;
  return (
    <main className="login">
      <form action={login} className="login-card">
        <div className="login-brand">
          <Logo size={60} />
          <div>
            <h1>Leme</h1>
            <p className="muted" style={{ marginTop: 4 }}>Você no comando do seu dinheiro.</p>
          </div>
        </div>
        <label className="field">
          E-mail
          <input name="email" type="email" autoComplete="email" placeholder="voce@email.com" required />
        </label>
        <label className="field">
          Senha
          <input name="password" type="password" autoComplete="current-password" placeholder="••••••••" required />
        </label>
        {erro && <div className="notice error small">E-mail ou senha incorretos.</div>}
        <SubmitButton className="btn block" pendingText="Entrando…">Entrar</SubmitButton>
        <p className="login-foot">Seus dados bancários chegam via Open Finance, só com a sua autorização.</p>
      </form>
    </main>
  );
}
