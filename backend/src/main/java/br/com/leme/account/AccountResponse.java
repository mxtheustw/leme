package br.com.leme.account;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(
        String id,
        String name,
        AccountType type,
        String subtype,
        BigDecimal balance,
        BigDecimal creditLimit,
        BigDecimal availableCredit,
        Instant updatedAt
) {

    static AccountResponse from(Account account) {
        return new AccountResponse(account.getId(), account.getName(), account.getType(), account.getSubtype(),
                account.getBalance(), account.getCreditLimit(), account.getAvailableCredit(), account.getUpdatedAt());
    }
}
