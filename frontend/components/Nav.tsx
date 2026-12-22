"use client";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Icon, type IconName } from "./Icon";
import { Logo } from "./Logo";

type NavLink = { href: string; label: string; icon: IconName };

const LINKS: NavLink[] = [
  { href: "/", label: "Início", icon: "home" },
  { href: "/transacoes", label: "Extrato", icon: "list" },
  { href: "/chat", label: "Assistente", icon: "sparkle" },
  { href: "/assinaturas", label: "Alertas", icon: "bell" },
  { href: "/config", label: "Ajustes", icon: "settings" },
];

function isActive(path: string, href: string) {
  return href === "/" ? path === "/" : path.startsWith(href);
}

/** Menu lateral no computador e barra de abas flutuante no celular. */
export function Nav({ unread }: { unread: number }) {
  const path = usePathname();
  return (
    <>
      <aside className="sidebar">
        <div className="brand">
          <Logo size={36} />
          <div>
            Leme
            <small>Você no comando do seu dinheiro</small>
          </div>
        </div>
        {LINKS.map((l) => (
          <Link key={l.href} href={l.href} className={isActive(path, l.href) ? "side-link active" : "side-link"}>
            <Icon name={l.icon} />
            <span>{l.label}</span>
            {l.href === "/assinaturas" && unread > 0 && <span className="badge">{unread}</span>}
          </Link>
        ))}
        <div className="side-cta">
          <div className="row" style={{ gap: 8, fontWeight: 600 }}>
            <Icon name="sparkle" size={16} /> Pergunte ao Leme
          </div>
          <p>“Quanto gastei com delivery este mês?”</p>
          <Link href="/chat" className="btn small block">Abrir assistente</Link>
        </div>
      </aside>

      <nav className="tabbar" aria-label="Navegação principal">
        {LINKS.map((l) => {
          const active = isActive(path, l.href);
          if (l.href === "/chat") {
            return (
              <Link key={l.href} href={l.href} className={active ? "tab chat active" : "tab chat"} aria-label={l.label}>
                <span className="tab-fab"><Icon name={l.icon} /></span>
              </Link>
            );
          }
          return (
            <Link key={l.href} href={l.href} className={active ? "tab active" : "tab"}>
              <Icon name={l.icon} />
              <span>{l.label}</span>
              {l.href === "/assinaturas" && unread > 0 && <span className="badge">{unread}</span>}
            </Link>
          );
        })}
      </nav>
    </>
  );
}
