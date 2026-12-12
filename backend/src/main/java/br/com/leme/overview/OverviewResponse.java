package br.com.leme.overview;

import br.com.leme.insight.AlertResponse;
import br.com.leme.insight.Subscription;
import br.com.leme.transaction.CategoryTotal;
import br.com.leme.transaction.MonthSummary;
import br.com.leme.transaction.MonthTotals;
import br.com.leme.transaction.TransactionRow;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Tudo o que a tela de visão geral mostra, numa resposta só.
 *
 * @param previousTotals      mês anterior; no mês corrente, só até o mesmo dia, para comparar de forma justa
 * @param spentChangePercent  variação do gasto em relação ao mês anterior; null quando não há base
 */
public record OverviewResponse(
        YearMonth month,
        boolean currentMonth,
        boolean hasAccounts,
        BigDecimal cash,
        BigDecimal cardBill,
        MonthTotals totals,
        MonthTotals previousTotals,
        Double spentChangePercent,
        List<CategoryTotal> categories,
        List<MonthSummary> lastMonths,
        List<TransactionRow> recentTransactions,
        List<Subscription> upcomingSubscriptions,
        List<AlertResponse> latestAlerts
) {
}
