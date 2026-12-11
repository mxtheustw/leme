package br.com.leme.transaction;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Regra aprendida quando o usuário corrige uma categoria: transações com a mesma chave recebem a mesma categoria. */
@Entity
@Table(name = "rules")
public class Rule {

    @EmbeddedId
    private RuleId id;

    @Column(nullable = false)
    private String category;

    protected Rule() {
    }

    public Rule(RuleId id, String category) {
        this.id = id;
        this.category = category;
    }

    public RuleId getId() { return id; }
    public String getCategory() { return category; }

    public void setCategory(String category) { this.category = category; }
}
