package br.com.leme.account;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ItemRepository extends JpaRepository<Item, String> {

    List<Item> findByUserId(Integer userId);

    List<Item> findByUserIdOrderByCreatedAt(Integer userId);

    /** Delete em massa (JPQL): não passa pelas entidades. Contas e transações saem pelo ON DELETE CASCADE do banco. */
    @Modifying
    @Query("delete from Item i where i.id = :id and i.user.id = :userId")
    int deleteByIdAndUserId(String id, Integer userId);

    @Query("select distinct i.user.id from Item i")
    List<Integer> findDistinctUserIds();
}
