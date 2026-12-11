package br.com.leme.transaction;

/** appliedToOthers: quantas outras transações a regra recategorizou. */
public record CategoryChangeResponse(String transactionId, String category, int appliedToOthers) {
}
