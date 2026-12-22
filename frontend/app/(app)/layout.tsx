import Link from "next/link";
import { Logo } from "@/components/Logo";
import { Nav } from "@/components/Nav";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/auth";
import { logout } from "../actions";

export const dynamic = "force-dynamic";
// No plano gratuito do Render a API "dorme": o primeiro acesso pode levar quase 1 minuto para acordá-la.
export const maxDuration = 60;

export default async function AppLayout({ children }: { children: React.ReactNode }) {
  const user = await requireUser();
  const { count } = await api<{ count: number }>("/api/alerts/unread-count");
  const initials = user.name.split(" ").map((p) => p[0]).slice(0, 2).join("").toUpperCase();
  return (
    <div className="shell">
      <Nav unread={count} assistant={user.assistant} />
      <main className="main">
        <div className="mobile-top">
          <div className="row" style={{ gap: 8, fontWeight: 700, fontSize: "1.05rem" }}>
            <Logo size={30} /> Leme
          </div>
          <Link href="/config" className="icon-bubble" style={{ width: 36, height: 36, borderRadius: 12, fontSize: "0.8rem", fontWeight: 700, color: "var(--text)" }} aria-label="Ajustes">
            {initials}
          </Link>
        </div>
        {user.demo && (
          <form action={logout} className="demo-bar" role="status">
            <span><b>Demonstração</b><span className="hide-sm"> · os dados são fictícios</span></span>
            <button type="submit" className="btn-link">Sair</button>
          </form>
        )}
        {children}
      </main>
    </div>
  );
}
