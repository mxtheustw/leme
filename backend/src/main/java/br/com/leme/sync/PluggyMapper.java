package br.com.leme.sync;

import br.com.leme.pluggy.PluggyAccount;
import br.com.leme.pluggy.PluggyTransaction;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Regras de conversão dos dados da Pluggy para o nosso modelo. Funções puras, fáceis de testar. */
final class PluggyMapper {

    static final String NO_DESCRIPTION = "(sem descrição)";

    private PluggyMapper() {
    }

    /** Normaliza o sinal: DEBIT sempre negativo, CREDIT sempre positivo; outros tipos mantêm o valor. */
    static BigDecimal signedAmount(PluggyTransaction tx) {
        BigDecimal amount = tx.amount() == null ? BigDecimal.ZERO : tx.amount();
        return switch (tx.type() == null ? "" : tx.type()) {
            case "DEBIT" -> amount.abs().negate();
            case "CREDIT" -> amount.abs();
            default -> amount;
        };
    }

    /** A Pluggy manda data e hora (ex.: 2026-12-01T03:00:00.000Z); guardamos só a data. */
    static LocalDate date(PluggyTransaction tx) {
        return LocalDate.parse(tx.date().substring(0, 10));
    }

    static String description(PluggyTransaction tx) {
        return firstNonBlank(tx.description(), NO_DESCRIPTION);
    }

    static String merchant(PluggyTransaction tx) {
        if (tx.merchant() == null) {
            return null;
        }
        return firstNonBlank(tx.merchant().businessName(), tx.merchant().name());
    }

    static String accountName(PluggyAccount account) {
        return firstNonBlank(account.marketingName(), account.name());
    }

    static BigDecimal creditLimit(PluggyAccount account) {
        return account.creditData() == null ? null : account.creditData().creditLimit();
    }

    static BigDecimal availableCredit(PluggyAccount account) {
        return account.creditData() == null ? null : account.creditData().availableCreditLimit();
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second == null || second.isBlank() ? null : second;
    }
}
