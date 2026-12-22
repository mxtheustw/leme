package br.com.leme.demo;

import br.com.leme.demo.DemoDataService.DemoTransaction;
import br.com.leme.demo.DemoDataService.DemoTransactions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DemoTransactionsTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    List<DemoTransaction> generate(LocalDate today) {
        return new DemoTransactions(today, 6).generate();
    }

    @Test
    void coversSixMonthsAndNeverGoesPastToday() {
        List<DemoTransaction> txs = generate(TODAY);

        assertThat(txs).extracting(DemoTransaction::date)
                .allSatisfy(date -> assertThat(date).isBetween(LocalDate.of(2026, 7, 1), TODAY));
        assertThat(txs).extracting(DemoTransaction::id).doesNotHaveDuplicates();
    }

    @Test
    void sameDaySameData() {
        assertThat(generate(TODAY)).isEqualTo(generate(TODAY));
        assertThat(generate(TODAY)).isNotEqualTo(generate(TODAY.plusDays(1)));
    }

    @Test
    void paysSalaryEveryMonthAndRaisesNetflixInTheLatestCharge() {
        List<DemoTransaction> txs = generate(TODAY);

        assertThat(txs).filteredOn(t -> t.category().equals("Salário")).hasSize(6)
                .allSatisfy(t -> assertThat(t.amount()).isPositive());
        assertThat(txs).filteredOn(t -> t.description().equals("NETFLIX.COM"))
                .extracting(DemoTransaction::date, DemoTransaction::amount)
                .contains(
                        org.assertj.core.groups.Tuple.tuple(LocalDate.of(2026, 11, 9), new BigDecimal("-44.90")),
                        org.assertj.core.groups.Tuple.tuple(LocalDate.of(2026, 12, 9), new BigDecimal("-55.90")));
    }

    @Test
    void spendingIsNegativeWithTwoDecimals() {
        assertThat(generate(TODAY)).filteredOn(t -> t.category().equals("Mercado"))
                .isNotEmpty()
                .allSatisfy(t -> {
                    assertThat(t.amount()).isNegative();
                    assertThat(t.amount().scale()).isEqualTo(2);
                });
    }
}
