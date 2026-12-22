"use client";
import { useFormStatus } from "react-dom";

/** Botão de formulário que mostra um spinner e um texto de espera enquanto a ação roda. */
export function SubmitButton({ children, pendingText, className = "btn" }: { children: React.ReactNode; pendingText: string; className?: string }) {
  const { pending } = useFormStatus();
  return (
    <button className={className} type="submit" disabled={pending} aria-busy={pending}>
      {pending ? (
        <>
          <span className="spinner" aria-hidden />
          {pendingText}
        </>
      ) : (
        children
      )}
    </button>
  );
}
