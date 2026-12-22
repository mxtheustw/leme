import Link from "next/link";
import { syncNow } from "@/app/actions";
import { Icon, type IconName } from "./Icon";
import { SyncTile } from "./SyncTile";

const LINKS: { href: string; k: string; v: string; icon: IconName; feature?: boolean }[] = [
  { href: "/chat", k: "Perguntar", v: "ao Leme", icon: "sparkle", feature: true },
  { href: "/transacoes", k: "Ver", v: "Extrato", icon: "list" },
  { href: "/assinaturas", k: "Ver", v: "Assinaturas", icon: "repeat" },
];

/** Atalhos do Início: sincronizar agora e ir direto para as telas mais usadas. */
export function QuickActions() {
  return (
    <nav className="quick" aria-label="Ações rápidas">
      {LINKS.slice(0, 1).map((l) => <QuickLink key={l.href} {...l} />)}
      <form action={syncNow}>
        <input type="hidden" name="back" value="/" />
        <SyncTile />
      </form>
      {LINKS.slice(1).map((l) => <QuickLink key={l.href} {...l} />)}
    </nav>
  );
}

function QuickLink({ href, k, v, icon, feature }: (typeof LINKS)[number]) {
  return (
    <Link href={href} className={feature ? "quick-tile feature" : "quick-tile"}>
      <span className="quick-icon"><Icon name={icon} /></span>
      <span className="quick-label">
        <span className="quick-k">{k}</span>
        <span className="quick-v">{v}</span>
      </span>
    </Link>
  );
}
