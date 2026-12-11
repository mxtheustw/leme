package br.com.leme.transaction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RuleRepository extends JpaRepository<Rule, RuleId> {

    List<Rule> findByIdUserId(Integer userId);
}
