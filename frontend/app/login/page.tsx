import { redirect } from "next/navigation";

export const maxDuration = 60; // a API pode estar acordando (plano gratuito do Render)
import { getUser } from "@/lib/auth";
import { login } from "../actions";
import { Logo } from "@/components/Logo";

export default async function LoginPage({ searchParams }: { searchParams: Promise<{ erro?: string }> }) {
  if (await getUser()) redirect("/");
  const { erro } = await searchParams;
  return (
    <main className="login">
      <form action={login} className="card">
        <div className="row">
          <Logo size={36} />
          <h1>Leme</h1>
        </div>
        <p className="muted">Você no comando do seu dinheiro.</p>
        <label className="field">
          E-mail
          <input name="email" type="email" autoComplete="email" required />
        </label>
        <label className="field">
          Senha
          <input name="password" type="password" autoComplete="current-password" required />
        </label>
        {erro && <p className="error small">E-mail ou senha incorretos.</p>}
        <button className="btn" type="submit">Entrar</button>
      </form>
    </main>
  );
}
