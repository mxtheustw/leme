package br.com.leme.overview;

import br.com.leme.account.AccountResponse;
import br.com.leme.account.AccountService;
import br.com.leme.account.AccountType;
import br.com.leme.insight.AlertResponse;
import br.com.leme.insight.InsightService;
import br.com.leme.insight.Subscription;
import br.com.leme.transaction.MonthTotals;
import br.com.leme.transaction.TransactionFilter;
import br.com.leme.transaction.TransactionReports;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

@Service
public class OverviewService {

    static final int CHART_MONTHS = 6;
    static final int RECENT_TRANSACTIONS = 8;
    static final int LATEST_ALERTS = 3;
    static final int UPCOMING_DAYS = 10;

    private final AccountService accounts;
    private final TransactionReports reports;
    private final InsightService insights;
    private final Clock clock;

    public OverviewService(AccountService accounts, TransactionReports reports, InsightService insights, Clock clock) {
        this.accounts = accounts;
        this.reports = reports;
        this.insights = insights;
        this.clock = clock;
    }

    /** month nulo: mês corrente. */
    public OverviewResponse overview(Integer userId, YearMonth month) {
        LocalDate today = LocalDate.now(clock);
        YearMonth current = YearMonth.from(today);
        YearMonth selected = month == null ? current : month;
        boolean isCurrent = selected.equals(current);

        LocalDate from = selected.atDay(1);
        LocalDate to = selected.plusMonths(1).atDay(1);
        // Para comparar de forma justa, o mês anterior é cortado no mesmo dia do mês
        LocalDate previousFrom = selected.minusMonths(1).atDay(1);
        LocalDate previousTo = isCurrent ? previousFrom.plusDays(today.getDayOfMonth()) : from;

        List<AccountResponse> accountList = accounts.accounts(userId);
        MonthTotals totals = reports.totals(userId, from, to);
        MonthTotals previousTotals = reports.totals(userId, previousFrom, previousTo);

        List<Subscription> upcoming = insights.subscriptions(userId).stream()
                .filter(Subscription::active)
                .filter(sub -> !sub.nextDate().isBefore(today) && !sub.nextDate().isAfter(today.plusDays(UPCOMING_DAYS)))
                .sorted(Comparator.comparing(Subscription::nextDate))
                .toList();

        return new OverviewResponse(
                selected,
                isCurrent,
                !accountList.isEmpty(),
                sumBalances(accountList, AccountType.BANK),
                sumBalances(accountList, AccountType.CREDIT),
                totals,
                previousTotals,
                changePercent(totals.spent(), previousTotals.spent()),
                reports.spendingByCategory(userId, from, to),
                reports.lastMonths(userId, selected, CHART_MONTHS),
                reports.list(userId, new TransactionFilter(null, null, null, null, null, RECENT_TRANSACTIONS)),
                upcoming,
                insights.latestAlerts(userId, LATEST_ALERTS).stream().map(AlertResponse::from).toList());
    }

    private static BigDecimal sumBalances(List<AccountResponse> accounts, AccountType type) {
        return accounts.stream()
                .filter(account -> account.type() == type)
                .map(AccountResponse::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    static Double changePercent(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return null;
        }
        return (current.doubleValue() / previous.doubleValue() - 1) * 100;
    }
}
