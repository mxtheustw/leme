import Link from "next/link";
import { addMonths, monthLong } from "@/lib/format";
import { Icon } from "./Icon";

/** Seletor de mês: ‹ dezembro 2026 › (não avança além do mês atual). */
export function MonthNav({ month, isCurrent, basePath = "/" }: { month: string; isCurrent: boolean; basePath?: string }) {
  return (
    <div className="month-nav">
      <Link href={`${basePath}?mes=${addMonths(month, -1)}`} aria-label="Mês anterior">
        <Icon name="chevronLeft" size={18} />
      </Link>
      <span className="label">{monthLong(month)}</span>
      {isCurrent ? (
        <span className="disabled" aria-hidden><Icon name="chevronRight" size={18} /></span>
      ) : (
        <Link href={`${basePath}?mes=${addMonths(month, 1)}`} aria-label="Próximo mês">
          <Icon name="chevronRight" size={18} />
        </Link>
      )}
    </div>
  );
}
