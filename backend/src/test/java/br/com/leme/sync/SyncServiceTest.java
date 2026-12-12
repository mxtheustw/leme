package br.com.leme.sync;

import br.com.leme.MutableClock;
import br.com.leme.TestcontainersConfig;
import br.com.leme.account.AccountRepository;
import br.com.leme.account.Item;
import br.com.leme.account.ItemRepository;
import br.com.leme.config.TimeConfig;
import br.com.leme.insight.AlertKind;
import br.com.leme.insight.AlertRepository;
import br.com.leme.pluggy.PluggyAccount;
import br.com.leme.pluggy.PluggyClient;
import br.com.leme.pluggy.PluggyException;
import br.com.leme.pluggy.PluggyTransaction;
import br.com.leme.transaction.CategorySource;
import br.com.leme.transaction.TransactionRepository;
import br.com.leme.user.User;
import br.com.leme.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@Import({TestcontainersConfig.class, SyncServiceTest.FixedClockConfig.class})
class SyncServiceTest {

    /** 11/12/2026 às 9h em Brasília. */
    static final Instant NOW = Instant.parse("2026-12-11T12:00:00Z");
    static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(NOW, TimeConfig.ZONE);
        }
    }

    @MockitoBean PluggyClient pluggy;

    @Autowired SyncService syncService;
    @Autowired UserRepository users;
    @Autowired ItemRepository items;
    @Autowired AccountRepository accounts;
    @Autowired TransactionRepository transactions;
    @Autowired AlertRepository alerts;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired MutableClock clock;

    User user;

    @BeforeEach
    void setUp() {
        jdbc.execute("TRUNCATE users CASCADE");
        clock.set(NOW);
        user = users.save(new User("Matheus", "matheus@example.com", "hash"));
    }

    @Test
    void firstSyncFetchesTwelveMonthsAndNormalizesSigns() {
        items.save(new Item("item-1", user, "Nubank"));
        when(pluggy.listAccounts("item-1")).thenReturn(List.of(bankAccount("acc-1", "1500.00")));
        when(pluggy.listTransactions("acc-1", TODAY.minusDays(365), TODAY)).thenReturn(List.of(
                pluggyTx("tx-1", "DEBIT", "45.90", "IFOOD"),
                pluggyTx("tx-2", "CREDIT", "-3000.00", "SALARIO")));

        SyncReport report = syncService.syncUser(user.getId());

        assertThat(report).isEqualTo(new SyncReport(1, 1, 2, 2, 0, List.of()));
        assertThat(accounts.findById("acc-1")).get()
                .satisfies(a -> assertThat(a.getBalance()).isEqualByComparingTo("1500.00"));
        assertThat(transactions.findById("tx-1")).get()
                .satisfies(t -> assertThat(t.getAmount()).isEqualByComparingTo("-45.90"));
        assertThat(transactions.findById("tx-2")).get()
                .satisfies(t -> assertThat(t.getAmount()).isEqualByComparingTo("3000.00"));
        assertThat(items.findById("item-1")).get()
                .satisfies(i -> {
                    assertThat(i.getLastSyncAt()).isEqualTo(NOW);
                    assertThat(i.getLastError()).isNull();
                });
    }

    @Test
    void resyncFetchesLastTwentyDaysAndKeepsTheCategory() {
        items.save(new Item("item-1", user, "Nubank"));
        when(pluggy.listAccounts("item-1")).thenReturn(List.of(bankAccount("acc-1", "1500.00")));
        when(pluggy.listTransactions(eq("acc-1"), any(), any())).thenReturn(List.of(pluggyTx("tx-1", "DEBIT", "45.90", "IFOOD")));
        syncService.syncUser(user.getId());

        // O usuário categoriza a transação; no dia seguinte o banco ajusta o valor
        tx.executeWithoutResult(status ->
                transactions.findById("tx-1").orElseThrow().categorize("Alimentação", CategorySource.USER));
        clock.set(NOW.plusSeconds(86_400));
        when(pluggy.listTransactions(eq("acc-1"), any(), any())).thenReturn(List.of(pluggyTx("tx-1", "DEBIT", "49.90", "IFOOD")));

        syncService.syncUser(user.getId());

        verify(pluggy).listTransactions("acc-1", TODAY.minusDays(20), TODAY.plusDays(1));
        assertThat(transactions.findById("tx-1")).get().satisfies(t -> {
            assertThat(t.getAmount()).isEqualByComparingTo("-49.90");
            assertThat(t.getCategory()).isEqualTo("Alimentação");
            assertThat(t.getCategorySource()).isEqualTo(CategorySource.USER);
        });
        assertThat(transactions.count()).isEqualTo(1);
    }

    @Test
    void oneFailingBankDoesNotStopTheOthers() {
        items.save(new Item("item-ok", user, "Nubank"));
        items.save(new Item("item-broken", user, "Itaú"));
        when(pluggy.listAccounts("item-ok")).thenReturn(List.of(bankAccount("acc-1", "10.00")));
        when(pluggy.listTransactions(eq("acc-1"), any(), any())).thenReturn(List.of(pluggyTx("tx-1", "DEBIT", "1.00", "X")));
        when(pluggy.listAccounts("item-broken")).thenThrow(new PluggyException("Pluggy /accounts falhou (500): fora do ar"));

        SyncReport report = syncService.syncUser(user.getId());

        assertThat(report.items()).isEqualTo(1);
        assertThat(report.transactions()).isEqualTo(1);
        assertThat(report.errors()).singleElement().asString().startsWith("item-broken: ").contains("fora do ar");
        assertThat(items.findById("item-broken")).get().satisfies(i -> {
            assertThat(i.getLastError()).contains("fora do ar");
            assertThat(i.getLastSyncAt()).isNull();
        });
        assertThat(items.findById("item-ok")).get().satisfies(i -> assertThat(i.getLastSyncAt()).isEqualTo(NOW));
    }

    @Test
    void failureRollsBackPartialChangesOfThatBank() {
        items.save(new Item("item-1", user, "Nubank"));
        when(pluggy.listAccounts("item-1")).thenReturn(List.of(bankAccount("acc-1", "10.00"), bankAccount("acc-2", "20.00")));
        when(pluggy.listTransactions(eq("acc-1"), any(), any())).thenReturn(List.of(pluggyTx("tx-1", "DEBIT", "1.00", "X")));
        when(pluggy.listTransactions(eq("acc-2"), any(), any())).thenThrow(new PluggyException("timeout"));

        syncService.syncUser(user.getId());

        assertThat(accounts.count()).isZero();
        assertThat(transactions.count()).isZero();
        assertThat(items.findById("item-1")).get().satisfies(i -> assertThat(i.getLastError()).isEqualTo("timeout"));
    }

    @Test
    void createsAlertsOnlyOnce() {
        items.save(new Item("item-1", user, "Nubank"));
        when(pluggy.listAccounts("item-1")).thenReturn(List.of(bankAccount("acc-1", "10.00")));
        when(pluggy.listTransactions(eq("acc-1"), any(), any())).thenReturn(List.of(
                pluggyTx("tx-1", "DEBIT", "89.90", "MERCADO EXTRA"),
                pluggyTx("tx-2", "DEBIT", "89.90", "MERCADO EXTRA")));

        SyncReport first = syncService.syncUser(user.getId());
        SyncReport second = syncService.syncUser(user.getId());

        assertThat(first.newAlerts()).isEqualTo(1);
        assertThat(second.newAlerts()).isZero();
        assertThat(alerts.findByUserIdOrderByCreatedAtDesc(user.getId())).singleElement().satisfies(alert -> {
            assertThat(alert.getKind()).isEqualTo(AlertKind.DUPLICATE);
            assertThat(alert.getKey()).isEqualTo("dup:tx-1:tx-2");
            assertThat(alert.isRead()).isFalse();
        });
    }

    private static PluggyAccount bankAccount(String id, String balance) {
        return new PluggyAccount(id, "BANK", "CHECKING_ACCOUNT", "CONTA", null, "123", new BigDecimal(balance), null);
    }

    private static PluggyTransaction pluggyTx(String id, String type, String amount, String description) {
        return new PluggyTransaction(id, "acc-1", description, new BigDecimal(amount), "2026-12-01T03:00:00.000Z",
                type, "POSTED", "Food", null);
    }
}
