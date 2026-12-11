package br.com.leme.insight;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Cobrança recorrente detectada nas transações.
 *
 * @param amount         valor positivo da última cobrança
 * @param previousAmount valor da cobrança anterior
 * @param active         se houve cobrança nos últimos 45 dias
 */
public record Subscription(
        String key,
        String name,
        String category,
        BigDecimal amount,
        BigDecimal previousAmount,
        int count,
        LocalDate firstDate,
        LocalDate lastDate,
        LocalDate nextDate,
        boolean active
) {
}
