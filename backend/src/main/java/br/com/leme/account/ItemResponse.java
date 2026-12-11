package br.com.leme.account;

import java.time.Instant;

public record ItemResponse(String id, String label, Instant lastSyncAt, String lastError) {

    static ItemResponse from(Item item) {
        return new ItemResponse(item.getId(), item.getLabel(), item.getLastSyncAt(), item.getLastError());
    }
}
