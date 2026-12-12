package br.com.leme.transaction;

import java.time.LocalDate;

/** Filtros da lista de transações. Todos opcionais; "to" é exclusivo. */
public record TransactionFilter(String query, String category, LocalDate from, LocalDate to, String accountId, int limit) {
}
