package br.com.leme.sync;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Sincronização diária de todos os usuários (substitui o cron da Vercel). */
@Component
@ConditionalOnProperty(name = "leme.sync.scheduler.enabled", havingValue = "true")
class SyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(SyncScheduler.class);

    private final SyncService syncService;

    SyncScheduler(SyncService syncService) {
        this.syncService = syncService;
    }

    @Scheduled(cron = "${leme.sync.scheduler.cron}", zone = "America/Sao_Paulo")
    void syncAllUsers() {
        for (Integer userId : syncService.usersWithConnections()) {
            try {
                SyncReport report = syncService.syncUser(userId);
                log.info("Sincronização do usuário {}: {}", userId, report);
            } catch (RuntimeException e) {
                log.error("Sincronização do usuário {} falhou", userId, e);
            }
        }
    }
}
