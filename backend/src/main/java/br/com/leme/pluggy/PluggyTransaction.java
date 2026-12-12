package br.com.leme.pluggy;

import java.math.BigDecimal;

public record PluggyTransaction(
        String id,
        String accountId,
        String description,
        BigDecimal amount,
        String date,
        String type,
        String status,
        String category,
        Merchant merchant
) {

    public record Merchant(String name, String businessName) {
    }
}
