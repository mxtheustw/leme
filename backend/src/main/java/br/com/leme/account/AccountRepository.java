package br.com.leme.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccountRepository extends JpaRepository<Account, String> {

    List<Account> findByUserIdOrderByTypeAscNameAsc(Integer userId);
}
