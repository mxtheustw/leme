"use client";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { Icon } from "./Icon";

/**
 * Aviso flutuante para o resultado de uma ação (vem na URL como ?ok= ou ?erro=).
 * Some sozinho depois de alguns segundos e limpa a URL, para não reaparecer ao recarregar.
 */
export function Toast({ ok, error }: { ok?: string; error?: string }) {
  const message = error ?? ok;
  const [open, setOpen] = useState(Boolean(message));
  const router = useRouter();
  const path = usePathname();

  useEffect(() => {
    if (!message) return;
    setOpen(true);
    const hide = setTimeout(() => setOpen(false), error ? 9000 : 5000);
    const clean = setTimeout(() => router.replace(path, { scroll: false }), error ? 9400 : 5400);
    return () => {
      clearTimeout(hide);
      clearTimeout(clean);
    };
  }, [message, error, path, router]);

  if (!message) return null;
  return (
    <div className={`toast ${error ? "error" : ""} ${open ? "show" : ""}`} role={error ? "alert" : "status"}>
      <span className="toast-icon"><Icon name={error ? "alert" : "check"} size={16} strokeWidth={2.4} /></span>
      <span>{message}</span>
      <button type="button" className="toast-close" onClick={() => setOpen(false)} aria-label="Fechar aviso">
        <Icon name="x" size={14} />
      </button>
    </div>
  );
}
