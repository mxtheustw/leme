import Link from "next/link";
import { syncNow } from "@/app/actions";
import { Icon, type IconName } from "./Icon";
import { SyncTile } from "./SyncTile";

const LINKS: { href: string; label: string; icon: IconName }[] = [
  { href: "/transacoes", label: "Extrato", icon: "list" },
  { href: "/chat", label: "Perguntar", icon: "sparkle" },
  { href: "/assinaturas", label: "Assinaturas", icon: "repeat" },
];

/** Atalhos do Início: sincronizar agora e ir direto para as telas mais usadas. */
export function QuickActions() {
  return (
    <nav className="quick" aria-label="Ações rápidas">
      <form action={syncNow}>
        <input type="hidden" name="back" value="/" />
        <SyncTile />
      </form>
      {LINKS.map((l) => (
        <Link key={l.href} href={l.href} className="quick-tile">
          <span className="quick-icon"><Icon name={l.icon} /></span>
          <span>{l.label}</span>
        </Link>
      ))}
    </nav>
  );
}
