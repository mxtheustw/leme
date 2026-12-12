package br.com.leme.insight;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface AlertRepository extends JpaRepository<Alert, Integer> {

    List<Alert> findByUserIdOrderByCreatedAtDesc(Integer userId);

    List<Alert> findByUserIdOrderByCreatedAtDescIdDesc(Integer userId, Limit limit);

    long countByUserIdAndReadFalse(Integer userId);

    @Modifying
    @Query("update Alert a set a.read = true where a.user.id = :userId and a.read = false")
    int markAllRead(Integer userId);

    boolean existsByUserIdAndKey(Integer userId, String key);

    @Query("select a.key from Alert a where a.user.id = :userId")
    Set<String> findKeysByUserId(Integer userId);
}
