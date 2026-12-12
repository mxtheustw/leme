package br.com.leme.insight;

import br.com.leme.transaction.Categories;
import br.com.leme.transaction.TransactionSnapshot;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Detecta cobranças recorrentes mensais (assinaturas). Lógica pura, sem banco:
 * recebe as transações e a data de hoje e devolve as assinaturas.
 */
@Component
public class SubscriptionDetector {

    /** "3/10", "03 / 12" ou "parc": compras parceladas não são assinaturas. */
    private static final Pattern INSTALLMENT = Pattern.compile("(\\b\\d{1,2}\\s?/\\s?\\d{1,2}\\b)|parc", Pattern.CASE_INSENSITIVE);
    private static final int MIN_KEY_LENGTH = 3;
    private static final int MIN_INTERVAL_DAYS = 25;
    private static final int MAX_INTERVAL_DAYS = 35;
    private static final int RECENT_CHARGES = 4;
    private static final double MAX_PRICE_VARIATION = 0.25;
    private static final int ACTIVE_DAYS = 45;

    public List<Subscription> detect(List<TransactionSnapshot> transactions, LocalDate today) {
        Map<String, List<TransactionSnapshot>> groups = new LinkedHashMap<>();
        for (TransactionSnapshot tx : transactions) {
            if (!tx.isSpending() || INSTALLMENT.matcher(tx.description()).find()) {
                continue;
            }
            String key = Categories.descriptionKey(tx.description());
            if (key.length() < MIN_KEY_LENGTH) {
                continue;
            }
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(tx);
        }

        List<Subscription> subscriptions = new ArrayList<>();
        groups.forEach((key, group) -> toSubscription(key, group, today).ifPresent(subscriptions::add));
        subscriptions.sort(Comparator.comparing(Subscription::amount).reversed());
        return subscriptions;
    }

    private Optional<Subscription> toSubscription(String key, List<TransactionSnapshot> group, LocalDate today) {
        List<TransactionSnapshot> sorted = group.stream().sorted(Comparator.comparing(TransactionSnapshot::date)).toList();

        // Uma cobrança por mês. Tolera um mês repetido (fica a última); mais que isso não é assinatura típica.
        Map<YearMonth, TransactionSnapshot> byMonth = new LinkedHashMap<>();
        int repeatedMonths = 0;
        for (TransactionSnapshot tx : sorted) {
            if (byMonth.put(YearMonth.from(tx.date()), tx) != null) {
                repeatedMonths++;
            }
        }
        if (repeatedMonths > 1) {
            return Optional.empty();
        }
        List<TransactionSnapshot> charges = List.copyOf(byMonth.values());
        if (charges.size() < 2) {
            return Optional.empty();
        }

        double medianInterval = Stats.median(IntStream.range(1, charges.size())
                .mapToObj(i -> (double) daysBetween(charges.get(i - 1).date(), charges.get(i).date()))
                .toList());
        if (medianInterval < MIN_INTERVAL_DAYS || medianInterval > MAX_INTERVAL_DAYS) {
            return Optional.empty();
        }

        // Preço estável: as últimas cobranças não variam mais de 25% em relação à mediana
        List<Double> amounts = charges.stream().map(tx -> tx.amount().abs().doubleValue()).toList();
        List<Double> recent = amounts.subList(Math.max(0, amounts.size() - RECENT_CHARGES), amounts.size());
        double medianAmount = Stats.median(recent);
        if (recent.stream().anyMatch(amount -> Math.abs(amount - medianAmount) / medianAmount > MAX_PRICE_VARIATION)) {
            return Optional.empty();
        }

        TransactionSnapshot last = charges.getLast();
        TransactionSnapshot previous = charges.get(charges.size() - 2);
        return Optional.of(new Subscription(
                key,
                InsightFormat.pretty(last.description()),
                last.category(),
                last.amount().abs(),
                previous.amount().abs(),
                charges.size(),
                charges.getFirst().date(),
                last.date(),
                last.date().plusDays(Math.round(medianInterval)),
                daysBetween(last.date(), today) <= ACTIVE_DAYS));
    }

    static long daysBetween(LocalDate from, LocalDate to) {
        return ChronoUnit.DAYS.between(from, to);
    }
}
