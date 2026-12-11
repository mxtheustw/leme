package br.com.leme.insight;

import java.time.Instant;

public record AlertResponse(Integer id, AlertKind kind, String title, String body, boolean read, Instant createdAt) {

    public static AlertResponse from(Alert alert) {
        return new AlertResponse(alert.getId(), alert.getKind(), alert.getTitle(), alert.getBody(), alert.isRead(),
                alert.getCreatedAt());
    }
}
