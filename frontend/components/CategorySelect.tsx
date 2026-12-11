"use client";
import { useTransition } from "react";
import { setCategory } from "@/app/actions";
import { CATEGORIES } from "@/lib/categories";

export function CategorySelect({ txId, value }: { txId: string; value: string | null }) {
  const [pending, start] = useTransition();
  return (
    <select
      className="cat-select"
      defaultValue={value ?? ""}
      disabled={pending}
      aria-label="Categoria"
      onChange={(e) => {
        const cat = e.target.value;
        const remember = window.confirm("Usar essa categoria também para transações parecidas (agora e no futuro)?");
        start(() => setCategory(txId, cat, remember));
      }}
    >
      {!value && <option value="">Sem categoria</option>}
      {CATEGORIES.map((c) => (
        <option key={c} value={c}>
          {c}
        </option>
      ))}
    </select>
  );
}
