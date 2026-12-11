package br.com.leme.transaction;

import br.com.leme.account.Account;
import br.com.leme.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** amount tem sinal: negativo é saída, positivo é entrada. */
@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    private String merchant;

    @Column(name = "pluggy_category")
    private String pluggyCategory;

    private String category;

    @Column(name = "category_source")
    private CategorySource categorySource;

    private String status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Transaction() {
    }

    public Transaction(String id, User user, Account account, LocalDate date, String description, BigDecimal amount) {
        this.id = id;
        this.user = user;
        this.account = account;
        this.date = date;
        this.description = description;
        this.amount = amount;
    }

    public String getId() { return id; }
    public User getUser() { return user; }
    public Account getAccount() { return account; }
    public LocalDate getDate() { return date; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public String getMerchant() { return merchant; }
    public String getPluggyCategory() { return pluggyCategory; }
    public String getCategory() { return category; }
    public CategorySource getCategorySource() { return categorySource; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }

    public void setMerchant(String merchant) { this.merchant = merchant; }
    public void setPluggyCategory(String pluggyCategory) { this.pluggyCategory = pluggyCategory; }
    public void setStatus(String status) { this.status = status; }

    public void categorize(String category, CategorySource source) {
        this.category = category;
        this.categorySource = source;
    }
}
