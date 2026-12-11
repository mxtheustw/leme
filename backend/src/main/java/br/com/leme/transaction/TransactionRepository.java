package br.com.leme.transaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, String> {

    List<Transaction> findByUserIdAndDateBetweenOrderByDateDesc(Integer userId, LocalDate from, LocalDate to);

    Optional<Transaction> findByIdAndUserId(String id, Integer userId);

    /** Transações que o usuário não categorizou à mão (as que uma regra nova pode alterar). */
    @Query("""
            select t from Transaction t
            where t.user.id = :userId and (t.categorySource is null or t.categorySource <> :manual)
            """)
    List<Transaction> findNotCategorizedBy(Integer userId, CategorySource manual);

    /** Projeção: busca só as colunas necessárias, sem montar entidades completas. */
    @Query("""
            select new br.com.leme.transaction.TransactionSnapshot(t.id, t.date, t.description, t.amount, t.category)
            from Transaction t
            where t.user.id = :userId and t.date >= :since
            order by t.date, t.id
            """)
    List<TransactionSnapshot> findSnapshots(Integer userId, LocalDate since);
}
