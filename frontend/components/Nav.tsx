"use client";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Logo } from "./Logo";

const LINKS = [
  { href: "/", label: "Início", icon: "M3 11l9-8 9 8v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z" },
  { href: "/transacoes", label: "Transações", icon: "M4 6h16M4 12h16M4 18h10" },
  { href: "/chat", label: "Conversar", icon: "M4 5h16v11H8l-4 4z" },
  { href: "/assinaturas", label: "Alertas", icon: "M6 16V11a6 6 0 1 1 12 0v5l2 2H4zM10 20a2 2 0 0 0 4 0" },
  { href: "/config", label: "Ajustes", icon: "M4 6h9m4 0h3M4 12h3m4 0h9M4 18h11m4 0h1M15 4v4M9 10v4M17 16v4" },
];

export function Nav({ unread }: { unread: number }) {
  const path = usePathname();
  return (
    <nav className="nav">
      <div className="brand">
        <Logo /> Leme
      </div>
      {LINKS.map((l) => {
        const active = l.href === "/" ? path === "/" : path.startsWith(l.href);
        return (
          <Link key={l.href} href={l.href} className={active ? "nav-link active" : "nav-link"}>
            <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round" strokeLinecap="round">
              <path d={l.icon} />
            </svg>
            <span>{l.label}</span>
            {l.href === "/assinaturas" && unread > 0 && <span className="badge">{unread}</span>}
          </Link>
        );
      })}
    </nav>
  );
}
