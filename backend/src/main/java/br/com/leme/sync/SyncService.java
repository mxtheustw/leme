package br.com.leme.sync;

import br.com.leme.account.Item;
import br.com.leme.account.ItemRepository;
import br.com.leme.categorization.CategorizationService;
import br.com.leme.demo.DemoGuard;
import br.com.leme.insight.InsightService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class SyncService {

    private static final Logger log = LoggerFactory.getLogger(SyncService.class);
    private static final int MAX_ERROR_LENGTH = 500;

    private final ItemRepository items;
    private final ItemSynchronizer synchronizer;
    private final CategorizationService categorization;
    private final InsightService insights;
    private final DemoGuard demo;

    public SyncService(ItemRepository items, ItemSynchronizer synchronizer, CategorizationService categorization,
                       InsightService insights, DemoGuard demo) {
        this.items = items;
        this.synchronizer = synchronizer;
        this.categorization = categorization;
        this.insights = insights;
        this.demo = demo;
    }

    /** Sincroniza todos os bancos do usuário. Um banco com erro não impede os outros. */
    public SyncReport syncUser(Integer userId) {
        demo.requireRealAccount(userId, "sincronizar com os bancos");
        int itemCount = 0;
        int accountCount = 0;
        int transactionCount = 0;
        List<String> errors = new ArrayList<>();

        for (Item item : items.findByUserId(userId)) {
            try {
                ItemSyncResult result = synchronizer.sync(item.getId());
                itemCount++;
                accountCount += result.accounts();
                transactionCount += result.transactions();
            } catch (RuntimeException e) {
                String message = truncate(String.valueOf(e.getMessage()));
                log.warn("Falha ao sincronizar o item {} do usuário {}: {}", item.getId(), userId, message);
                errors.add(item.getId() + ": " + message);
                synchronizer.markFailed(item.getId(), message);
            }
        }
        // Categoriza antes dos alertas: a regra de "categoria acima da média" depende das categorias.
        int categorized = categorization.categorizePending(userId);
        int newAlerts = insights.refreshAlerts(userId).size();
        return new SyncReport(itemCount, accountCount, transactionCount, categorized, newAlerts, List.copyOf(errors));
    }

    public List<Integer> usersWithConnections() {
        // A sincronização diária pula a demonstração: as conexões dela não existem na Pluggy
        return items.findDistinctUserIds().stream().filter(userId -> !demo.isDemo(userId)).toList();
    }

    private static String truncate(String message) {
        return message.length() <= MAX_ERROR_LENGTH ? message : message.substring(0, MAX_ERROR_LENGTH);
    }
}
