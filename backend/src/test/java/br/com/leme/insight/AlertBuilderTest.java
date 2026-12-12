package br.com.leme.insight;

import br.com.leme.transaction.TransactionSnapshot;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static br.com.leme.insight.Txs.spend;
import static br.com.leme.insight.Txs.tx;
import static org.assertj.core.api.Assertions.assertThat;

class AlertBuilderTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    final AlertBuilder builder = new AlertBuilder();

    List<AlertDraft> alerts(List<TransactionSnapshot> txs, List<Subscription> subs, LocalDate today) {
        return builder.build(txs, subs, today);
    }

    List<AlertDraft> alerts(List<TransactionSnapshot> txs) {
        return alerts(txs, List.of(), TODAY);
    }

    static Subscription sub(int count, String first, String last, String previous, String amount, boolean active) {
        return new Subscription("netflix com", "Netflix.com", "Assinaturas", new BigDecimal(amount),
                previous == null ? null : new BigDecimal(previous), count,
                LocalDate.parse(first), LocalDate.parse(last), LocalDate.parse(last).plusDays(30), active);
    }

    @Nested
    class NewSubscription {

        @Test
        void alertsWhenSecondChargeAppearsWithin70Days() {
            List<AlertDraft> result = alerts(List.of(), List.of(sub(2, "2026-10-10", "2026-11-10", "55.90", "55.90", true)), TODAY);

            assertThat(result).singleElement().satisfies(alert -> {
                assertThat(alert.key()).isEqualTo("sub:netflix com");
                assertThat(alert.kind()).isEqualTo(AlertKind.SUBSCRIPTION);
                assertThat(alert.title()).isEqualTo("Nova cobrança recorrente: Netflix.com");
                assertThat(alert.body()).isEqualTo(
                        "Apareceu nos últimos 2 meses, cerca de R$ 55,90 por mês. Próxima prevista por volta de 10/12/2026.");
            });
        }

        @Test
        void ignoresOldOrInactiveOrLongRunningSubscriptions() {
            assertThat(alerts(List.of(), List.of(sub(2, "2026-10-05", "2026-11-05", "55.90", "55.90", true)), TODAY))
                    .as("primeira cobrança há 71 dias").isEmpty();
            assertThat(alerts(List.of(), List.of(sub(3, "2026-10-10", "2026-12-10", "55.90", "55.90", true)), TODAY))
                    .as("já tem 3 cobranças").isEmpty();
            assertThat(alerts(List.of(), List.of(sub(2, "2026-10-10", "2026-11-10", "55.90", "55.90", false)), TODAY))
                    .as("inativa").isEmpty();
        }
    }

    @Nested
    class PriceIncrease {

        @Test
        void alertsWhenPriceGoesUpMoreThan5Percent() {
            List<AlertDraft> result = alerts(List.of(), List.of(sub(4, "2026-09-01", "2026-12-01", "50.00", "60.00", true)), TODAY);

            assertThat(result).singleElement().satisfies(alert -> {
                assertThat(alert.key()).isEqualTo("price:netflix com:2026-12-01");
                assertThat(alert.kind()).isEqualTo(AlertKind.PRICE_INCREASE);
                assertThat(alert.title()).isEqualTo("Netflix.com ficou mais cara");
                assertThat(alert.body()).isEqualTo("Passou de R$ 50,00 para R$ 60,00 (+20%).");
            });
        }

        @Test
        void ignoresSmallIncreasesAndOldCharges() {
            // 50 * 1,05 + 0,50 = 53,00: precisa passar disso
            assertThat(alerts(List.of(), List.of(sub(4, "2026-09-01", "2026-12-01", "50.00", "53.00", true)), TODAY)).isEmpty();
            assertThat(alerts(List.of(), List.of(sub(4, "2026-08-01", "2026-11-14", "50.00", "60.00", true)), TODAY))
                    .as("última cobrança há 31 dias").isEmpty();
        }
    }

    @Nested
    class HighSpending {

        @Test
        void comparesWithTheTypicalAmountOfTheCategory() {
            List<TransactionSnapshot> txs = new ArrayList<>();
            for (int i = 1; i <= 5; i++) {
                txs.add(spend("2026-1" + (i % 2) + "-0" + i, "RESTAURANTE " + i, "50", "Alimentação"));
            }
            txs.add(tx("big-1", "2026-12-12", "CHURRASCARIA PREMIUM 123456", new BigDecimal("-180"), "Alimentação"));

            assertThat(alerts(txs)).singleElement().satisfies(alert -> {
                assertThat(alert.key()).isEqualTo("big:big-1");
                assertThat(alert.kind()).isEqualTo(AlertKind.HIGH_SPENDING);
                assertThat(alert.title()).isEqualTo("Gasto acima do normal: R$ 180,00");
                assertThat(alert.body()).isEqualTo(
                        "Churrascaria Premium em 12/12/2026, bem acima do seu típico em Alimentação (R$ 50,00).");
            });
        }

        @Test
        void requiresAtLeast150EvenWhenTypicalIsLow() {
            List<TransactionSnapshot> txs = new ArrayList<>();
            for (int i = 1; i <= 5; i++) {
                txs.add(spend("2026-11-0" + i, "CAFE " + i, "10", "Alimentação"));
            }
            txs.add(spend("2026-12-12", "CAFE CHIQUE", "140", "Alimentação"));

            // Aqui a regra de categoria dispara (R$ 140 contra média de R$ 16,67), mas a de gasto alto não
            assertThat(alerts(txs)).extracting(AlertDraft::kind).doesNotContain(AlertKind.HIGH_SPENDING);
        }

        @Test
        void withoutHistoryOnlyAlertsAbove1000() {
            assertThat(alerts(List.of(spend("2026-12-12", "LOJA NOVA", "1000.00", "Compras")))).isEmpty();
            assertThat(alerts(List.of(tx("tv", "2026-12-12", "LOJA NOVA", new BigDecimal("-1000.01"), "Compras"))))
                    .singleElement()
                    .satisfies(alert -> assertThat(alert.body()).isEqualTo("Loja Nova em 12/12/2026."));
        }

        @Test
        void onlyLooksAtTheLastSevenDays() {
            assertThat(alerts(List.of(spend("2026-12-07", "LOJA NOVA", "5000", "Compras")))).isEmpty();
        }

        @Test
        void ignoresTransfersAndIncome() {
            assertThat(alerts(List.of(
                    spend("2026-12-12", "TED PARA CORRETORA", "5000", "Investimentos"),
                    tx("salary", "2026-12-12", "SALARIO", new BigDecimal("8000"), "Salário")))).isEmpty();
        }
    }

    @Nested
    class Duplicate {

        @Test
        void alertsSameAmountSamePlaceSameDay() {
            List<AlertDraft> result = alerts(List.of(
                    tx("b", "2026-12-10", "MERCADO EXTRA 001", new BigDecimal("-89.90"), "Mercado"),
                    tx("a", "2026-12-10", "MERCADO EXTRA 002", new BigDecimal("-89.90"), "Mercado")));

            assertThat(result).singleElement().satisfies(alert -> {
                assertThat(alert.key()).isEqualTo("dup:a:b");
                assertThat(alert.kind()).isEqualTo(AlertKind.DUPLICATE);
                assertThat(alert.title()).isEqualTo("Possível cobrança duplicada: Mercado Extra");
                assertThat(alert.body()).isEqualTo("Duas cobranças de R$ 89,90 no mesmo dia. Vale conferir.");
            });
        }

        @Test
        void ignoresDifferentDaysAmountsOrSmallValues() {
            assertThat(alerts(List.of(
                    spend("2026-12-10", "MERCADO EXTRA", "89.90", "Mercado"),
                    spend("2026-12-11", "MERCADO EXTRA", "89.90", "Mercado")))).isEmpty();
            assertThat(alerts(List.of(
                    spend("2026-12-10", "MERCADO EXTRA", "89.90", "Mercado"),
                    spend("2026-12-10", "MERCADO EXTRA", "89.91", "Mercado")))).isEmpty();
            assertThat(alerts(List.of(
                    spend("2026-12-10", "PADARIA", "19.99", "Alimentação"),
                    spend("2026-12-10", "PADARIA", "19.99", "Alimentação")))).isEmpty();
        }

        @Test
        void ignoresPlacesUsedMoreThanFourTimesInAMonth() {
            List<TransactionSnapshot> txs = new ArrayList<>(List.of(
                    spend("2026-12-10", "IFOOD", "35", "Alimentação"),
                    spend("2026-12-10", "IFOOD", "35", "Alimentação")));
            txs.add(spend("2026-12-01", "IFOOD", "40", "Alimentação"));
            txs.add(spend("2026-12-03", "IFOOD", "42", "Alimentação"));
            assertThat(alerts(txs)).as("4 vezes ainda alerta").hasSize(1);

            txs.add(spend("2026-12-05", "IFOOD", "38", "Alimentação"));
            assertThat(alerts(txs)).as("5 vezes é delivery frequente").isEmpty();
        }

        @Test
        void onlyLooksAtTheLastTenDays() {
            assertThat(alerts(List.of(
                    spend("2026-12-04", "MERCADO EXTRA", "89.90", "Mercado"),
                    spend("2026-12-04", "MERCADO EXTRA", "89.90", "Mercado")))).isEmpty();
        }
    }

    @Nested
    class CategoryAboveAverage {

        List<TransactionSnapshot> lastThreeMonthsAt300() {
            return new ArrayList<>(List.of(
                    spend("2026-09-05", "BAR DO ZE", "300", "Lazer"),
                    spend("2026-10-05", "BAR DO ZE", "300", "Lazer"),
                    spend("2026-11-05", "BAR DO ZE", "300", "Lazer")));
        }

        @Test
        void alertsWhenMonthIs30PercentAboveAverage() {
            List<TransactionSnapshot> txs = lastThreeMonthsAt300();
            txs.add(spend("2026-12-02", "SHOW", "250", "Lazer"));
            txs.add(spend("2026-12-03", "CINEMA", "160", "Lazer"));

            assertThat(alerts(txs)).singleElement().satisfies(alert -> {
                assertThat(alert.key()).isEqualTo("cat:Lazer:2026-12");
                assertThat(alert.kind()).isEqualTo(AlertKind.CATEGORY);
                assertThat(alert.title()).isEqualTo("Lazer acima do normal este mês");
                assertThat(alert.body()).isEqualTo(
                        "Você já gastou R$ 410,00 em Lazer, contra uma média de R$ 300,00 nos últimos 3 meses.");
            });
        }

        @Test
        void ignoresSmallDifferences() {
            List<TransactionSnapshot> txs = lastThreeMonthsAt300();
            txs.add(spend("2026-12-02", "SHOW", "391", "Lazer")); // 30% acima, mas só R$ 91 a mais
            assertThat(alerts(txs)).isEmpty();
        }

        @Test
        void waitsUntilDayTenOfTheMonth() {
            List<TransactionSnapshot> txs = lastThreeMonthsAt300();
            txs.add(spend("2026-12-02", "SHOW", "900", "Lazer"));
            assertThat(alerts(txs, List.of(), LocalDate.of(2026, 12, 9))).isEmpty();
        }

        @Test
        void groupsUncategorizedSpendingAsOthers() {
            List<TransactionSnapshot> txs = new ArrayList<>(List.of(
                    spend("2026-09-05", "LOJA", "100"),
                    spend("2026-10-05", "LOJA", "100"),
                    spend("2026-11-05", "LOJA", "100"),
                    spend("2026-12-02", "LOJA", "400")));
            assertThat(alerts(txs)).extracting(AlertDraft::key).containsExactly("cat:Outros:2026-12");
        }
    }
}
