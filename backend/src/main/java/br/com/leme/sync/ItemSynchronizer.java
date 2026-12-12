package br.com.leme.sync;

import br.com.leme.account.Account;
import br.com.leme.account.AccountRepository;
import br.com.leme.account.AccountType;
import br.com.leme.account.Item;
import br.com.leme.account.ItemRepository;
import br.com.leme.config.TimeConfig;
import br.com.leme.pluggy.PluggyAccount;
import br.com.leme.pluggy.PluggyClient;
import br.com.leme.pluggy.PluggyTransaction;
import br.com.leme.transaction.Transaction;
import br.com.leme.transaction.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Sincroniza um item (um banco) por vez, cada um na sua própria transação de banco de dados:
 * se um banco falhar, só as alterações dele são desfeitas.
 */
@Service
class ItemSynchronizer {

    /** Primeira sincronização: 12 meses de histórico. */
    static final int FIRST_SYNC_DAYS = 365;
    /** Depois: os últimos 20 dias, para pegar ajustes e transações pendentes. */
    static final int RESYNC_DAYS = 20;

    private final ItemRepository items;
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final PluggyClient pluggy;
    private final Clock clock;

    ItemSynchronizer(ItemRepository items, AccountRepository accounts, TransactionRepository transactions,
                     PluggyClient pluggy, Clock clock) {
        this.items = items;
        this.accounts = accounts;
        this.transactions = transactions;
        this.pluggy = pluggy;
        this.clock = clock;
    }

    @Transactional
    public ItemSyncResult sync(String itemId) {
        Item item = items.findById(itemId).orElseThrow();
        LocalDate today = LocalDate.now(clock);
        LocalDate from = item.getLastSyncAt() == null
                ? today.minusDays(FIRST_SYNC_DAYS)
                : LocalDate.ofInstant(item.getLastSyncAt(), TimeConfig.ZONE).minusDays(RESYNC_DAYS);

        int accountCount = 0;
        int transactionCount = 0;
        for (PluggyAccount pluggyAccount : pluggy.listAccounts(item.getId())) {
            Account account = upsertAccount(item, pluggyAccount);
            List<PluggyTransaction> pluggyTransactions = pluggy.listTransactions(account.getId(), from, today);
            upsertTransactions(account, pluggyTransactions);
            accountCount++;
            transactionCount += pluggyTransactions.size();
        }
        item.markSynced(clock.instant());
        return new ItemSyncResult(accountCount, transactionCount);
    }

    @Transactional
    public void markFailed(String itemId, String error) {
        items.findById(itemId).ifPresent(item -> item.markFailed(error));
    }

    private Account upsertAccount(Item item, PluggyAccount data) {
        Account account = accounts.findById(data.id())
                .orElseGet(() -> {
                    Account created = new Account(data.id(), item, item.getUser(),
                            PluggyMapper.accountName(data), AccountType.valueOf(data.type()));
                    created.setSubtype(data.subtype());
                    created.setNumber(data.number());
                    return created;
                });
        account.setName(PluggyMapper.accountName(data));
        account.setBalance(data.balance() == null ? BigDecimal.ZERO : data.balance());
        account.setCreditLimit(PluggyMapper.creditLimit(data));
        account.setAvailableCredit(PluggyMapper.availableCredit(data));
        return accounts.save(account);
    }

    private void upsertTransactions(Account account, List<PluggyTransaction> data) {
        // Uma consulta só para descobrir quais já existem, em vez de uma por transação
        Map<String, Transaction> existing = transactions.findAllById(data.stream().map(PluggyTransaction::id).toList())
                .stream()
                .collect(Collectors.toMap(Transaction::getId, Function.identity()));

        List<Transaction> toSave = data.stream().map(tx -> {
            Transaction entity = existing.get(tx.id());
            if (entity == null) {
                entity = new Transaction(tx.id(), account.getUser(), account,
                        PluggyMapper.date(tx), PluggyMapper.description(tx), PluggyMapper.signedAmount(tx));
                entity.setPluggyCategory(tx.category());
            }
            entity.updateFromBank(PluggyMapper.date(tx), PluggyMapper.description(tx), PluggyMapper.signedAmount(tx),
                    PluggyMapper.merchant(tx), tx.status());
            return entity;
        }).toList();

        transactions.saveAll(toSave);
    }
}
