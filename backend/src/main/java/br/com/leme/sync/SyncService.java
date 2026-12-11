package br.com.leme.sync;

import br.com.leme.account.Item;
import br.com.leme.account.ItemRepository;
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

    public SyncService(ItemRepository items, ItemSynchronizer synchronizer) {
        this.items = items;
        this.synchronizer = synchronizer;
    }

    /** Sincroniza todos os bancos do usuário. Um banco com erro não impede os outros. */
    public SyncReport syncUser(Integer userId) {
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
        // Categorização (etapa 6) e alertas (etapa 3) entram aqui.
        return new SyncReport(itemCount, accountCount, transactionCount, List.copyOf(errors));
    }

    public List<Integer> usersWithConnections() {
        return items.findDistinctUserIds();
    }

    private static String truncate(String message) {
        return message.length() <= MAX_ERROR_LENGTH ? message : message.substring(0, MAX_ERROR_LENGTH);
    }
}
