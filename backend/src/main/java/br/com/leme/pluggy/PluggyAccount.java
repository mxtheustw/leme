package br.com.leme.pluggy;

import java.math.BigDecimal;

public record PluggyAccount(
        String id,
        String type,
        String subtype,
        String name,
        String marketingName,
        String number,
        BigDecimal balance,
        CreditData creditData
) {

    public record CreditData(BigDecimal creditLimit, BigDecimal availableCreditLimit) {
    }
}
