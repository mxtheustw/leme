package br.com.leme.transaction;

import java.math.BigDecimal;
import java.time.YearMonth;

public record MonthSummary(YearMonth month, BigDecimal spent, BigDecimal income) {
}
