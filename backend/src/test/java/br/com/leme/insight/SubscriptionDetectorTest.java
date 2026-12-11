package br.com.leme.insight;

import br.com.leme.transaction.TransactionSnapshot;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static br.com.leme.insight.Txs.spend;
import static br.com.leme.insight.Txs.tx;
import static org.assertj.core.api.Assertions.assertThat;

class SubscriptionDetectorTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    final SubscriptionDetector detector = new SubscriptionDetector();

    @Test
    void detectsMonthlyCharge() {
        List<Subscription> subs = detector.detect(List.of(
                spend("2026-09-10", "NETFLIX.COM 0001", "55.90", "Assinaturas"),
                spend("2026-10-10", "NETFLIX.COM 0002", "55.90", "Assinaturas"),
                spend("2026-11-10", "NETFLIX.COM 0003", "59.90", "Assinaturas")), TODAY);

        assertThat(subs).singleElement().satisfies(sub -> {
            assertThat(sub.key()).isEqualTo("netflix com");
            assertThat(sub.name()).isEqualTo("Netflix.com");
            assertThat(sub.category()).isEqualTo("Assinaturas");
            assertThat(sub.amount()).isEqualByComparingTo("59.90");
            assertThat(sub.previousAmount()).isEqualByComparingTo("55.90");
            assertThat(sub.count()).isEqualTo(3);
            assertThat(sub.firstDate()).isEqualTo("2026-09-10");
            assertThat(sub.lastDate()).isEqualTo("2026-11-10");
            assertThat(sub.nextDate()).isEqualTo("2026-12-11"); // mediana de 30,5 dias, arredondada para 31
            assertThat(sub.active()).isTrue();
        });
    }

    @Test
    void needsAtLeastTwoMonths() {
        assertThat(detector.detect(List.of(spend("2026-11-10", "NETFLIX", "55.90")), TODAY)).isEmpty();
    }

    @Test
    void ignoresInstallmentPurchases() {
        assertThat(detector.detect(List.of(
                spend("2026-10-05", "LOJA X 02/10", "100"),
                spend("2026-11-05", "LOJA X 03/10", "100"),
                spend("2026-10-07", "MAGAZINE PARCELA", "80"),
                spend("2026-11-07", "MAGAZINE PARCELA", "80")), TODAY)).isEmpty();
    }

    @Test
    void ignoresIncomeTransfersAndInvestments() {
        assertThat(detector.detect(List.of(
                spend("2026-10-05", "ALUGUEL MARIA", "1500", "Transferências"),
                spend("2026-11-05", "ALUGUEL MARIA", "1500", "Transferências"),
                spend("2026-10-06", "CDB BANCO", "500", "Investimentos"),
                spend("2026-11-06", "CDB BANCO", "500", "Investimentos"),
                tx("in-1", "2026-10-05", "SALARIO EMPRESA", new BigDecimal("5000"), null),
                tx("in-2", "2026-11-05", "SALARIO EMPRESA", new BigDecimal("5000"), null)), TODAY)).isEmpty();
    }

    @Test
    void ignoresKeysShorterThanThreeLetters() {
        assertThat(detector.detect(List.of(
                spend("2026-10-05", "XY 123", "30"),
                spend("2026-11-05", "XY 456", "30")), TODAY)).isEmpty();
    }

    @Test
    void ignoresChargesThatAreNotMonthly() {
        assertThat(detector.detect(List.of(
                spend("2026-08-01", "ACADEMIA", "100"),
                spend("2026-10-01", "ACADEMIA", "100"),
                spend("2026-12-01", "ACADEMIA", "100")), TODAY))
                .as("intervalo de ~60 dias").isEmpty();
    }

    @Test
    void ignoresPlacesChargedSeveralTimesPerMonth() {
        assertThat(detector.detect(List.of(
                spend("2026-10-05", "PADARIA", "20"),
                spend("2026-10-12", "PADARIA", "20"),
                spend("2026-10-19", "PADARIA", "20"),
                spend("2026-11-05", "PADARIA", "20")), TODAY)).isEmpty();
    }

    @Test
    void toleratesOneRepeatedMonth() {
        assertThat(detector.detect(List.of(
                spend("2026-09-10", "SPOTIFY", "21.90"),
                spend("2026-10-10", "SPOTIFY", "21.90"),
                spend("2026-10-11", "SPOTIFY", "21.90"),
                spend("2026-11-10", "SPOTIFY", "21.90")), TODAY)).hasSize(1);
    }

    @Test
    void ignoresChargesWithUnstablePrice() {
        assertThat(detector.detect(List.of(
                spend("2026-09-10", "POSTO SHELL", "100"),
                spend("2026-10-10", "POSTO SHELL", "250"),
                spend("2026-11-10", "POSTO SHELL", "90")), TODAY)).isEmpty();
    }

    @Test
    void marksAsInactiveAfter45DaysWithoutCharge() {
        List<Subscription> subs = detector.detect(List.of(
                spend("2026-08-20", "DISNEY PLUS", "33.90"),
                spend("2026-09-20", "DISNEY PLUS", "33.90"),
                spend("2026-10-20", "DISNEY PLUS", "33.90")), TODAY.plusDays(41));

        assertThat(subs).singleElement().satisfies(sub -> assertThat(sub.active()).isFalse());
    }

    @Test
    void sortsByAmountDescending() {
        List<TransactionSnapshot> txs = List.of(
                spend("2026-10-01", "SPOTIFY", "21.90"),
                spend("2026-11-01", "SPOTIFY", "21.90"),
                spend("2026-10-02", "NETFLIX", "55.90"),
                spend("2026-11-02", "NETFLIX", "55.90"));

        assertThat(detector.detect(txs, TODAY)).extracting(Subscription::key).containsExactly("netflix", "spotify");
    }
}
