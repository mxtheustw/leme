package br.com.leme.categorization;

import java.math.BigDecimal;

/** Transação ainda sem categoria: só os campos que a categorização usa. */
public record PendingTransaction(
        String id,
        String description,
        String merchant,
        BigDecimal amount,
        String pluggyCategory
) {
}
