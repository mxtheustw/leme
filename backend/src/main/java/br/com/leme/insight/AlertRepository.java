package br.com.leme.insight;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AlertRepository extends JpaRepository<Alert, Integer> {

    List<Alert> findByUserIdOrderByCreatedAtDesc(Integer userId);

    boolean existsByUserIdAndKey(Integer userId, String key);
}
