import { Nav } from "@/components/Nav";
import { requireUser } from "@/lib/auth";
import { sql } from "@/lib/db";

export const dynamic = "force-dynamic";

export default async function AppLayout({ children }: { children: React.ReactNode }) {
  const user = await requireUser();
  const [{ n }] = await sql<{ n: number }[]>`SELECT COUNT(*)::int AS n FROM alerts WHERE user_id = ${user.id} AND NOT read`;
  return (
    <div className="shell">
      <Nav unread={n} />
      <main className="main">{children}</main>
    </div>
  );
}
