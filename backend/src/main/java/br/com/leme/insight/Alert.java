package br.com.leme.insight;

import br.com.leme.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/** key identifica o alerta por usuário, para o mesmo alerta não ser criado duas vezes. */
@Entity
@Table(name = "alerts", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "key"}))
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String key;

    @Column(nullable = false)
    private AlertKind kind;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String body;

    @Column(nullable = false)
    private boolean read;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Alert() {
    }

    public Alert(User user, String key, AlertKind kind, String title, String body) {
        this.user = user;
        this.key = key;
        this.kind = kind;
        this.title = title;
        this.body = body;
    }

    public Integer getId() { return id; }
    public User getUser() { return user; }
    public String getKey() { return key; }
    public AlertKind getKind() { return kind; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public boolean isRead() { return read; }
    public Instant getCreatedAt() { return createdAt; }

    public void markRead() { this.read = true; }
}
