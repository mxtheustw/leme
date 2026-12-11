package br.com.leme.sync;

import br.com.leme.web.CurrentUserId;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sync")
class SyncController {

    private final SyncService syncService;

    SyncController(SyncService syncService) {
        this.syncService = syncService;
    }

    /** "Sincronizar agora" da tela de ajustes. Erros por banco vêm no relatório, não como falha HTTP. */
    @PostMapping
    SyncReport syncNow(@CurrentUserId Integer userId) {
        return syncService.syncUser(userId);
    }
}
