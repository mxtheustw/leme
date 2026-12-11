import { Nav } from "@/components/Nav";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/auth";

export const dynamic = "force-dynamic";
// No plano gratuito do Render a API "dorme": o primeiro acesso pode levar quase 1 minuto para acordá-la.
export const maxDuration = 60;

export default async function AppLayout({ children }: { children: React.ReactNode }) {
  await requireUser();
  const { count } = await api<{ count: number }>("/api/alerts/unread-count");
  return (
    <div className="shell">
      <Nav unread={count} />
      <main className="main">{children}</main>
    </div>
  );
}
