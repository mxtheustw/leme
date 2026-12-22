"use client";
import { useRef, useState, useTransition } from "react";
import { setCategory } from "@/app/actions";
import { CATEGORIES, categoryIcon } from "@/lib/categories";
import { Icon } from "./Icon";

/**
 * Troca a categoria de uma transação. Em vez do confirm() do navegador, abre uma
 * janelinha perguntando se o Leme deve lembrar a escolha para compras parecidas.
 */
export function CategorySelect({ txId, value }: { txId: string; value: string | null }) {
  const [pending, start] = useTransition();
  const [current, setCurrent] = useState(value ?? "");
  const [chosen, setChosen] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const dialog = useRef<HTMLDialogElement>(null);

  function apply(remember: boolean) {
    if (!chosen) return;
    const cat = chosen;
    dialog.current?.close();
    setCurrent(cat);
    start(async () => {
      await setCategory(txId, cat, remember);
      setSaved(true);
      setTimeout(() => setSaved(false), 1600);
    });
  }

  function cancel() {
    dialog.current?.close();
    setChosen(null);
  }

  return (
    <>
      <select
        className={saved ? "cat-select saved" : "cat-select"}
        value={current}
        disabled={pending}
        aria-label="Categoria"
        onChange={(e) => {
          setChosen(e.target.value);
          dialog.current?.showModal();
        }}
      >
        {!value && <option value="">Sem categoria</option>}
        {CATEGORIES.map((c) => (
          <option key={c} value={c}>{c}</option>
        ))}
      </select>
      {saved && <span className="saved-check" aria-label="Salvo"><Icon name="check" size={12} strokeWidth={3} /></span>}

      <dialog ref={dialog} className="sheet" onCancel={cancel} onClick={(e) => e.target === dialog.current && cancel()}>
        <div className="sheet-body">
          <span className="cat-icon" aria-hidden>{categoryIcon(chosen)}</span>
          <h3>Mudar para {chosen}?</h3>
          <p className="small muted">Quer que o Leme use essa categoria também para compras parecidas, agora e no futuro?</p>
          <div className="sheet-actions">
            <button type="button" className="btn" onClick={() => apply(true)}>Sim, lembrar</button>
            <button type="button" className="btn ghost" onClick={() => apply(false)}>Só nesta compra</button>
            <button type="button" className="btn-link" onClick={cancel}>Cancelar</button>
          </div>
        </div>
      </dialog>
    </>
  );
}
