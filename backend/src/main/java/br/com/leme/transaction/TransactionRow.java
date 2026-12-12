package br.com.leme.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Linha da lista de transações, já com o nome da conta. */
public record TransactionRow(
        String id,
        LocalDate date,
        String description,
        String merchant,
        BigDecimal amount,
        String category,
        String categorySource,
        String accountName
) {
}
