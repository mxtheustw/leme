package br.com.leme.account;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ItemRepository extends JpaRepository<Item, String> {

    List<Item> findByUserId(Integer userId);

    @Query("select distinct i.user.id from Item i")
    List<Integer> findDistinctUserIds();
}
