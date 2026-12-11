package br.com.leme.insight;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface AlertRepository extends JpaRepository<Alert, Integer> {

    List<Alert> findByUserIdOrderByCreatedAtDesc(Integer userId);

    boolean existsByUserIdAndKey(Integer userId, String key);

    @Query("select a.key from Alert a where a.user.id = :userId")
    Set<String> findKeysByUserId(Integer userId);
}
