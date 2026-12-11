package br.com.leme.transaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, String> {

    List<Transaction> findByUserIdAndDateBetweenOrderByDateDesc(Integer userId, LocalDate from, LocalDate to);

    /** Projeção: busca só as colunas necessárias, sem montar entidades completas. */
    @Query("""
            select new br.com.leme.transaction.TransactionSnapshot(t.id, t.date, t.description, t.amount, t.category)
            from Transaction t
            where t.user.id = :userId and t.date >= :since
            order by t.date, t.id
            """)
    List<TransactionSnapshot> findSnapshots(Integer userId, LocalDate since);
}
