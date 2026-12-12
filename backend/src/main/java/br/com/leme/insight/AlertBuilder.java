package br.com.leme.insight;

import br.com.leme.transaction.Categories;
import br.com.leme.transaction.TransactionSnapshot;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static br.com.leme.insight.InsightFormat.date;
import static br.com.leme.insight.InsightFormat.money;
import static br.com.leme.insight.InsightFormat.pretty;
import static br.com.leme.insight.SubscriptionDetector.daysBetween;

/** Gera os alertas a partir das transações e das assinaturas detectadas. Lógica pura, sem banco. */
@Component
public class AlertBuilder {

    // 1. Assinatura nova
    static final int NEW_SUBSCRIPTION_MAX_AGE_DAYS = 70;
    // 2. Aumento de preço
    static final BigDecimal PRICE_INCREASE_FACTOR = new BigDecimal("1.05");
    static final BigDecimal PRICE_INCREASE_MIN = new BigDecimal("0.50");
    static final int PRICE_INCREASE_MAX_AGE_DAYS = 30;
    // 3. Gasto fora do padrão
    static final int HIGH_SPENDING_WINDOW_DAYS = 7;
    static final int HIGH_SPENDING_HISTORY_DAYS = 180;
    static final int HIGH_SPENDING_MIN_HISTORY = 5;
    static final double HIGH_SPENDING_MULTIPLIER = 3;
    static final double HIGH_SPENDING_FLOOR = 150;
    static final double HIGH_SPENDING_WITHOUT_HISTORY = 1000;
    // 4. Cobrança duplicada
    static final int DUPLICATE_WINDOW_DAYS = 10;
    static final int FREQUENCY_WINDOW_DAYS = 30;
    static final int MAX_FREQUENCY = 4;
    static final BigDecimal DUPLICATE_MIN_AMOUNT = new BigDecimal("20");
    // 5. Categoria acima da média
    static final int CATEGORY_CHECK_FROM_DAY = 10;
    static final int CATEGORY_HISTORY_MONTHS = 3;
    static final BigDecimal CATEGORY_FACTOR = new BigDecimal("1.3");
    static final BigDecimal CATEGORY_MIN_DIFFERENCE = new BigDecimal("100");

    public List<AlertDraft> build(List<TransactionSnapshot> transactions, List<Subscription> subscriptions, LocalDate today) {
        List<TransactionSnapshot> spending = transactions.stream().filter(TransactionSnapshot::isSpending).toList();
        List<AlertDraft> alerts = new ArrayList<>();
        subscriptionAlerts(subscriptions, today, alerts);
        highSpendingAlerts(spending, today, alerts);
        duplicateAlerts(spending, today, alerts);
        categoryAlerts(spending, today, alerts);
        return alerts;
    }

    /** 1. Assinatura nova e 2. aumento de preço. */
    private void subscriptionAlerts(List<Subscription> subscriptions, LocalDate today, List<AlertDraft> alerts) {
        for (Subscription sub : subscriptions) {
            if (!sub.active()) {
                continue;
            }
            if (sub.count() == 2 && daysBetween(sub.firstDate(), today) <= NEW_SUBSCRIPTION_MAX_AGE_DAYS) {
                alerts.add(new AlertDraft(
                        "sub:" + sub.key(),
                        AlertKind.SUBSCRIPTION,
                        "Nova cobrança recorrente: " + sub.name(),
                        "Apareceu nos últimos 2 meses, cerca de %s por mês. Próxima prevista por volta de %s."
                                .formatted(money(sub.amount()), date(sub.nextDate()))));
            }
            BigDecimal previous = sub.previousAmount();
            if (previous != null && previous.signum() > 0
                    && sub.amount().compareTo(previous.multiply(PRICE_INCREASE_FACTOR).add(PRICE_INCREASE_MIN)) > 0
                    && daysBetween(sub.lastDate(), today) <= PRICE_INCREASE_MAX_AGE_DAYS) {
                long percent = Math.round((sub.amount().doubleValue() / previous.doubleValue() - 1) * 100);
                alerts.add(new AlertDraft(
                        "price:" + sub.key() + ":" + sub.lastDate(),
                        AlertKind.PRICE_INCREASE,
                        sub.name() + " ficou mais cara",
                        "Passou de %s para %s (+%d%%).".formatted(money(previous), money(sub.amount()), percent)));
            }
        }
    }

    /** 3. Gasto da última semana muito acima do típico da categoria. */
    private void highSpendingAlerts(List<TransactionSnapshot> spending, LocalDate today, List<AlertDraft> alerts) {
        LocalDate historyStart = today.minusDays(HIGH_SPENDING_HISTORY_DAYS);
        for (TransactionSnapshot tx : spending) {
            if (daysBetween(tx.date(), today) > HIGH_SPENDING_WINDOW_DAYS) {
                continue;
            }
            List<Double> history = spending.stream()
                    .filter(other -> !other.id().equals(tx.id())
                            && Objects.equals(other.category(), tx.category())
                            && !other.date().isBefore(historyStart))
                    .map(other -> other.amount().abs().doubleValue())
                    .toList();
            double amount = tx.amount().abs().doubleValue();
            boolean hasHistory = history.size() >= HIGH_SPENDING_MIN_HISTORY;
            double typical = Stats.median(history);
            boolean unusual = hasHistory
                    ? amount > Math.max(HIGH_SPENDING_MULTIPLIER * typical, HIGH_SPENDING_FLOOR)
                    : amount > HIGH_SPENDING_WITHOUT_HISTORY;
            if (unusual) {
                String comparison = hasHistory
                        ? ", bem acima do seu típico em %s (%s)".formatted(tx.category(), money(BigDecimal.valueOf(typical)))
                        : "";
                alerts.add(new AlertDraft(
                        "big:" + tx.id(),
                        AlertKind.HIGH_SPENDING,
                        "Gasto acima do normal: " + money(tx.amount().abs()),
                        "%s em %s%s.".formatted(pretty(tx.description()), date(tx.date()), comparison)));
            }
        }
    }

    /**
     * 4. Possível cobrança duplicada: mesmo valor, mesmo lugar, mesmo dia,
     * ignorando lugares onde você compra com muita frequência (ex.: delivery diário).
     */
    private void duplicateAlerts(List<TransactionSnapshot> spending, LocalDate today, List<AlertDraft> alerts) {
        Map<String, Integer> frequency = new HashMap<>();
        for (TransactionSnapshot tx : spending) {
            if (daysBetween(tx.date(), today) <= FREQUENCY_WINDOW_DAYS) {
                frequency.merge(Categories.descriptionKey(tx.description()), 1, Integer::sum);
            }
        }
        List<TransactionSnapshot> recent = spending.stream()
                .filter(tx -> daysBetween(tx.date(), today) <= DUPLICATE_WINDOW_DAYS)
                .toList();
        for (int i = 0; i < recent.size(); i++) {
            for (int j = i + 1; j < recent.size(); j++) {
                TransactionSnapshot a = recent.get(i);
                TransactionSnapshot b = recent.get(j);
                String key = Categories.descriptionKey(a.description());
                if (a.amount().compareTo(b.amount()) == 0
                        && a.date().equals(b.date())
                        && key.equals(Categories.descriptionKey(b.description()))
                        && frequency.getOrDefault(key, 0) <= MAX_FREQUENCY
                        && a.amount().abs().compareTo(DUPLICATE_MIN_AMOUNT) >= 0) {
                    String ids = a.id().compareTo(b.id()) < 0 ? a.id() + ":" + b.id() : b.id() + ":" + a.id();
                    alerts.add(new AlertDraft(
                            "dup:" + ids,
                            AlertKind.DUPLICATE,
                            "Possível cobrança duplicada: " + pretty(a.description()),
                            "Duas cobranças de %s no mesmo dia. Vale conferir.".formatted(money(a.amount().abs()))));
                }
            }
        }
    }

    /** 5. Categoria com gasto do mês bem acima da média dos 3 meses anteriores (a partir do dia 10). */
    private void categoryAlerts(List<TransactionSnapshot> spending, LocalDate today, List<AlertDraft> alerts) {
        if (today.getDayOfMonth() < CATEGORY_CHECK_FROM_DAY) {
            return;
        }
        YearMonth currentMonth = YearMonth.from(today);
        LocalDate currentStart = currentMonth.atDay(1);
        LocalDate historyStart = currentMonth.minusMonths(CATEGORY_HISTORY_MONTHS).atDay(1);

        Map<String, BigDecimal> current = new LinkedHashMap<>();
        Map<String, BigDecimal> history = new HashMap<>();
        for (TransactionSnapshot tx : spending) {
            String category = tx.category() == null ? Categories.OTHERS : tx.category();
            if (!tx.date().isBefore(currentStart)) {
                current.merge(category, tx.amount().abs(), BigDecimal::add);
            } else if (!tx.date().isBefore(historyStart)) {
                history.merge(category, tx.amount().abs(), BigDecimal::add);
            }
        }
        current.forEach((category, value) -> {
            BigDecimal average = history.getOrDefault(category, BigDecimal.ZERO)
                    .divide(BigDecimal.valueOf(CATEGORY_HISTORY_MONTHS), 2, RoundingMode.HALF_UP);
            if (average.signum() > 0
                    && value.compareTo(average.multiply(CATEGORY_FACTOR)) > 0
                    && value.subtract(average).compareTo(CATEGORY_MIN_DIFFERENCE) > 0) {
                alerts.add(new AlertDraft(
                        "cat:" + category + ":" + currentMonth,
                        AlertKind.CATEGORY,
                        category + " acima do normal este mês",
                        "Você já gastou %s em %s, contra uma média de %s nos últimos 3 meses."
                                .formatted(money(value), category, money(average))));
            }
        });
    }
}
