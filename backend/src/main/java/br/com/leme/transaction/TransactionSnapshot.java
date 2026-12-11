package br.com.leme.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Visão enxuta de uma transação, só com o que os cálculos precisam. amount negativo é saída. */
public record TransactionSnapshot(String id, LocalDate date, String description, BigDecimal amount, String category) {

    /** Saída de dinheiro que conta como gasto (exclui transferências, investimentos, fatura e receitas). */
    public boolean isSpending() {
        return amount.signum() < 0 && !Categories.isNeutralOrIncome(category);
    }
}
