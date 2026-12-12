package br.com.leme.transaction;

import java.math.BigDecimal;

/** Gasto e receita de um período, sem transferências, investimentos e fatura. */
public record MonthTotals(BigDecimal spent, BigDecimal income) {
}
