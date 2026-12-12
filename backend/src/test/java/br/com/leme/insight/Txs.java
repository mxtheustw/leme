package br.com.leme.insight;

import br.com.leme.transaction.TransactionSnapshot;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

/** Atalhos para montar transações nos testes. */
final class Txs {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    private Txs() {
    }

    /** Gasto (valor negativo) sem categoria. */
    static TransactionSnapshot spend(String date, String description, String amount) {
        return spend(date, description, amount, null);
    }

    static TransactionSnapshot spend(String date, String description, String amount, String category) {
        return tx("tx-" + SEQUENCE.incrementAndGet(), date, description, new BigDecimal(amount).negate(), category);
    }

    static TransactionSnapshot tx(String id, String date, String description, BigDecimal amount, String category) {
        return new TransactionSnapshot(id, LocalDate.parse(date), description, amount, category);
    }
}
