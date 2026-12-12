package br.com.leme.categorization;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
class CategorizationRepository {

    private final JdbcClient jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    CategorizationRepository(JdbcClient jdbc, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
    }

    List<PendingTransaction> findPending(Integer userId, int limit) {
        return jdbc.sql("""
                        SELECT id, description, merchant, amount, pluggy_category
                        FROM transactions
                        WHERE user_id = :userId AND category IS NULL
                        ORDER BY date DESC, id
                        LIMIT :limit
                        """)
                .param("userId", userId).param("limit", limit)
                .query(PendingTransaction.class)
                .list();
    }

    /**
     * Grava tudo num único batch JDBC, numa transação. "category IS NULL" protege a escolha
     * do usuário: se ele categorizou à mão enquanto a IA pensava, a escolha dele fica.
     *
     * @return quantas transações foram de fato atualizadas
     */
    @Transactional
    int save(Integer userId, List<CategoryAssignment> assignments) {
        SqlParameterSource[] batch = assignments.stream()
                .map(assignment -> new MapSqlParameterSource()
                        .addValue("userId", userId)
                        .addValue("id", assignment.transactionId())
                        .addValue("category", assignment.category())
                        .addValue("source", assignment.source().dbValue()))
                .toArray(SqlParameterSource[]::new);
        int[] counts = namedJdbc.batchUpdate("""
                UPDATE transactions SET category = :category, category_source = :source
                WHERE id = :id AND user_id = :userId AND category IS NULL
                """, batch);
        int updated = 0;
        for (int count : counts) {
            // Alguns drivers devolvem SUCCESS_NO_INFO (-2) em batch: conta como atualizada.
            updated += count == 0 ? 0 : 1;
        }
        return updated;
    }
}
