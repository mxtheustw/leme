package br.com.leme.transaction;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Consultas de leitura das telas, em SQL. A escrita fica com o JPA; aqui são relatórios
 * (somas, agrupamentos, filtros dinâmicos), mais claros e eficientes em SQL puro.
 */
@Repository
public class TransactionReports {

    private static final List<String> NEUTRAL = List.copyOf(Categories.NEUTRAL);
    private static final List<String> INCOME = List.copyOf(Categories.INCOME);

    /** Exclui transferências, investimentos e fatura. */
    private static final String NOT_NEUTRAL = "COALESCE(category, '') NOT IN (:neutral)";
    private static final String SPENT = "COALESCE(-SUM(amount) FILTER (WHERE amount < 0 AND COALESCE(category, '') NOT IN (:income)), 0)";
    private static final String INCOME_SUM = "COALESCE(SUM(amount) FILTER (WHERE amount > 0), 0)";

    private final JdbcClient jdbc;

    public TransactionReports(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Totais entre from (inclusivo) e to (exclusivo). */
    public MonthTotals totals(Integer userId, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                        SELECT %s AS spent, %s AS income
                        FROM transactions
                        WHERE user_id = :userId AND date >= :from AND date < :to AND %s
                        """.formatted(SPENT, INCOME_SUM, NOT_NEUTRAL))
                .param("userId", userId).param("from", from).param("to", to)
                .param("neutral", NEUTRAL).param("income", INCOME)
                .query(MonthTotals.class)
                .single();
    }

    /** Gasto por categoria no período, do maior para o menor. Sem categoria conta como "Outros". */
    public List<CategoryTotal> spendingByCategory(Integer userId, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                        SELECT COALESCE(category, 'Outros') AS category, -SUM(amount) AS total, COUNT(*) AS count
                        FROM transactions
                        WHERE user_id = :userId AND date >= :from AND date < :to AND amount < 0
                          AND %s AND COALESCE(category, '') NOT IN (:income)
                        GROUP BY 1
                        HAVING -SUM(amount) > 0
                        ORDER BY 2 DESC
                        """.formatted(NOT_NEUTRAL))
                .param("userId", userId).param("from", from).param("to", to)
                .param("neutral", NEUTRAL).param("income", INCOME)
                .query(CategoryTotal.class)
                .list();
    }

    /** Gasto e receita dos últimos meses até lastMonth, inclusive. Meses sem movimento vêm zerados. */
    public List<MonthSummary> lastMonths(Integer userId, YearMonth lastMonth, int months) {
        YearMonth first = lastMonth.minusMonths(months - 1L);
        Map<String, MonthTotals> byMonth = new HashMap<>();
        jdbc.sql("""
                        SELECT to_char(date, 'YYYY-MM') AS month, %s AS spent, %s AS income
                        FROM transactions
                        WHERE user_id = :userId AND date >= :from AND date < :to AND %s
                        GROUP BY 1
                        """.formatted(SPENT, INCOME_SUM, NOT_NEUTRAL))
                .param("userId", userId).param("from", first.atDay(1)).param("to", lastMonth.plusMonths(1).atDay(1))
                .param("neutral", NEUTRAL).param("income", INCOME)
                .query((rs, rowNum) -> byMonth.put(rs.getString("month"),
                        new MonthTotals(rs.getBigDecimal("spent"), rs.getBigDecimal("income"))))
                .list();

        return IntStream.range(0, months)
                .mapToObj(first::plusMonths)
                .map(month -> {
                    MonthTotals totals = byMonth.getOrDefault(month.toString(), new MonthTotals(BigDecimal.ZERO, BigDecimal.ZERO));
                    return new MonthSummary(month, totals.spent(), totals.income());
                })
                .toList();
    }

    /** Lista com filtros opcionais. O SQL é montado só com os filtros presentes, sempre com parâmetros. */
    public List<TransactionRow> list(Integer userId, TransactionFilter filter) {
        StringBuilder sql = new StringBuilder("""
                SELECT t.id, t.date, t.description, t.merchant, t.amount, t.category, t.category_source, a.name AS account_name
                FROM transactions t JOIN accounts a ON a.id = t.account_id
                WHERE t.user_id = :userId
                """);
        Map<String, Object> params = new HashMap<>();
        params.put("userId", userId);
        if (filter.query() != null && !filter.query().isBlank()) {
            sql.append(" AND (t.description ILIKE :query OR t.merchant ILIKE :query)");
            params.put("query", "%" + escapeLike(filter.query().trim()) + "%");
        }
        if (filter.category() != null) {
            sql.append(" AND t.category = :category");
            params.put("category", filter.category());
        }
        if (filter.from() != null) {
            sql.append(" AND t.date >= :from");
            params.put("from", filter.from());
        }
        if (filter.to() != null) {
            sql.append(" AND t.date < :to");
            params.put("to", filter.to());
        }
        if (filter.accountId() != null) {
            sql.append(" AND t.account_id = :accountId");
            params.put("accountId", filter.accountId());
        }
        sql.append(" ORDER BY t.date DESC, t.created_at DESC LIMIT :limit");
        params.put("limit", filter.limit());

        return jdbc.sql(sql.toString()).params(params).query(TransactionRow.class).list();
    }

    /** % e _ digitados pelo usuário são texto, não curingas do LIKE. */
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

}
