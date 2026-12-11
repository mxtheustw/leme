package br.com.leme.transaction;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Chave composta da tabela rules: (user_id, key). */
@Embeddable
public record RuleId(
        @Column(name = "user_id") Integer userId,
        @Column(name = "key") String key
) {
}
