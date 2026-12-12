package br.com.leme.account;

import br.com.leme.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/** Uma conexão da Pluggy: um banco ligado via Meu Pluggy. O id vem da própria Pluggy. */
@Entity
@Table(name = "items")
public class Item {

    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    private String label;

    @Column(name = "last_sync_at")
    private Instant lastSyncAt;

    @Column(name = "last_error")
    private String lastError;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Item() {
    }

    public Item(String id, User user, String label) {
        this.id = id;
        this.user = user;
        this.label = label;
    }

    public String getId() { return id; }
    public User getUser() { return user; }
    public String getLabel() { return label; }
    public Instant getLastSyncAt() { return lastSyncAt; }
    public String getLastError() { return lastError; }
    public Instant getCreatedAt() { return createdAt; }

    public void setLabel(String label) { this.label = label; }

    public void markSynced(Instant when) {
        this.lastSyncAt = when;
        this.lastError = null;
    }

    public void markFailed(String error) {
        this.lastError = error;
    }
}
