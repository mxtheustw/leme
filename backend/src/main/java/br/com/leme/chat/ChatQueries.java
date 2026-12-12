package br.com.leme.chat;

import br.com.leme.transaction.Categories;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Consultas que as ferramentas do chat executam. Datas inclusivas nas duas pontas. */
@Repository
class ChatQueries {

    enum Direction { OUT, IN }

    enum GroupBy { CATEGORY, MONTH, MERCHANT }

    record SearchFilter(LocalDate from, LocalDate to, String category, String text, Direction direction, int limit) {
    }

    record SearchItem(LocalDate date, String description, String merchant, BigDecimal amount, String category) {
    }

    /** sum e count consideram todas as transações do filtro, não só as listadas. */
    record SearchResult(BigDecimal sum, long count, List<SearchItem> items) {
    }

    record SummaryGroup(String group, BigDecimal total, long count) {
    }

    private record Aggregate(BigDecimal sum, long count) {
    }

    private static final int SUMMARY_LIMIT = 40;

    private final JdbcClient jdbc;

    ChatQueries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    SearchResult search(Integer userId, SearchFilter filter) {
        StringBuilder where = new StringBuilder("user_id = :userId AND date BETWEEN :from AND :to");
        Map<String, Object> params = new HashMap<>();
        params.put("userId", userId);
        params.put("from", filter.from());
        params.put("to", filter.to());
        if (filter.category() != null) {
            where.append(" AND category = :category");
            params.put("category", filter.category());
        }
        if (filter.text() != null) {
            where.append(" AND (description ILIKE :text OR merchant ILIKE :text)");
            params.put("text", "%" + escapeLike(filter.text()) + "%");
        }
        if (filter.direction() == Direction.OUT) {
            where.append(" AND amount < 0");
        } else if (filter.direction() == Direction.IN) {
            where.append(" AND amount > 0");
        }

        Aggregate aggregate = jdbc.sql("SELECT COALESCE(SUM(amount), 0) AS sum, COUNT(*) AS count FROM transactions WHERE " + where)
                .params(params)
                .query(Aggregate.class)
                .single();
        List<SearchItem> items = jdbc.sql("""
                        SELECT date, description, merchant, amount, category FROM transactions
                        WHERE %s ORDER BY date DESC, id LIMIT :limit
                        """.formatted(where))
                .params(params).param("limit", filter.limit())
                .query(SearchItem.class)
                .list();
        return new SearchResult(aggregate.sum(), aggregate.count(), items);
    }

    /** Ignora transferências, investimentos e fatura, que não são gasto nem receita. */
    List<SummaryGroup> summary(Integer userId, LocalDate from, LocalDate to, GroupBy groupBy, Direction direction) {
        // O trecho vem de um enum, nunca do texto do modelo: não há como injetar SQL por aqui.
        String key = switch (groupBy) {
            case CATEGORY -> "COALESCE(category, 'Outros')";
            case MONTH -> "to_char(date, 'YYYY-MM')";
            case MERCHANT -> "COALESCE(merchant, description)";
        };
        String sign = direction == Direction.IN ? "amount > 0" : "amount < 0";
        return jdbc.sql("""
                        SELECT %s AS "group", ABS(SUM(amount)) AS total, COUNT(*) AS count
                        FROM transactions
                        WHERE user_id = :userId AND date BETWEEN :from AND :to AND %s
                          AND COALESCE(category, '') NOT IN (:neutral)
                        GROUP BY 1 ORDER BY 2 DESC LIMIT :limit
                        """.formatted(key, sign))
                .param("userId", userId).param("from", from).param("to", to)
                .param("neutral", List.copyOf(Categories.NEUTRAL)).param("limit", SUMMARY_LIMIT)
                .query(SummaryGroup.class)
                .list();
    }

    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
