import { NextResponse } from "next/server";
import { sql } from "@/lib/db";
import { syncUser } from "@/lib/sync";

export const maxDuration = 300;
export const dynamic = "force-dynamic";

// A Vercel chama esta rota uma vez por dia (veja vercel.json) com
// "Authorization: Bearer <CRON_SECRET>".
export async function GET(req: Request) {
  const secret = process.env.CRON_SECRET;
  if (!secret || req.headers.get("authorization") !== `Bearer ${secret}`) {
    return NextResponse.json({ error: "Não autorizado" }, { status: 401 });
  }
  const users = await sql<{ id: number }[]>`SELECT DISTINCT user_id AS id FROM items`;
  const results: Record<number, unknown> = {};
  for (const u of users) {
    try {
      results[u.id] = await syncUser(u.id);
    } catch (e) {
      results[u.id] = { error: (e as Error).message };
    }
  }
  return NextResponse.json({ ok: true, results });
}
