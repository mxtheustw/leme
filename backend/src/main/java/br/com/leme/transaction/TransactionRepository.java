package br.com.leme.transaction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, String> {

    List<Transaction> findByUserIdAndDateBetweenOrderByDateDesc(Integer userId, LocalDate from, LocalDate to);
}
