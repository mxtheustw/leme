"use client";
import { useFormStatus } from "react-dom";
import { Icon } from "./Icon";

/** Botão de sincronizar: o ícone gira enquanto a API busca os dados na Pluggy. */
export function SyncTile() {
  const { pending } = useFormStatus();
  return (
    <button type="submit" className={pending ? "quick-tile busy" : "quick-tile"} disabled={pending} aria-live="polite">
      <span className="quick-icon"><Icon name="refresh" className="spin-on-busy" /></span>
      <span className="quick-label">
        <span className="quick-k">{pending ? "Buscando…" : "Atualizar"}</span>
        <span className="quick-v">{pending ? "Sincronizando" : "Bancos"}</span>
      </span>
    </button>
  );
}
