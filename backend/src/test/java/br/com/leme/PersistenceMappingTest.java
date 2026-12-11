package br.com.leme;

import br.com.leme.account.Account;
import br.com.leme.account.AccountRepository;
import br.com.leme.account.AccountType;
import br.com.leme.account.Item;
import br.com.leme.account.ItemRepository;
import br.com.leme.insight.Alert;
import br.com.leme.insight.AlertKind;
import br.com.leme.insight.AlertRepository;
import br.com.leme.transaction.CategorySource;
import br.com.leme.transaction.Rule;
import br.com.leme.transaction.RuleId;
import br.com.leme.transaction.RuleRepository;
import br.com.leme.transaction.Transaction;
import br.com.leme.transaction.TransactionRepository;
import br.com.leme.user.User;
import br.com.leme.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfig.class)
class PersistenceMappingTest {

    @Autowired UserRepository users;
    @Autowired ItemRepository items;
    @Autowired AccountRepository accounts;
    @Autowired TransactionRepository transactions;
    @Autowired RuleRepository rules;
    @Autowired AlertRepository alerts;
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;

    @Test
    void savesAndLoadsEveryEntity() {
        User user = users.save(new User("Matheus", "matheus@example.com", "hash"));
        Item item = items.save(new Item("item-1", user, "Nubank"));
        Account account = new Account("acc-1", item, user, "Conta corrente", AccountType.BANK);
        account.setBalance(new BigDecimal("1234.56"));
        account = accounts.save(account); // save() pode devolver outra instância (merge): use sempre o retorno

        Transaction tx = new Transaction("tx-1", user, account, LocalDate.of(2026, 12, 1), "IFOOD *RESTAURANTE", new BigDecimal("-45.90"));
        tx.categorize("Alimentação", CategorySource.AI);
        transactions.save(tx);

        rules.save(new Rule(new RuleId(user.getId(), "ifood"), "Alimentação"));
        alerts.save(new Alert(user, "assinatura:netflix", AlertKind.SUBSCRIPTION, "Nova assinatura", "Netflix: R$ 55,90"));

        entityManager.flush();
        entityManager.clear();

        assertThat(users.findByEmail("matheus@example.com")).get()
                .satisfies(u -> assertThat(u.getCreatedAt()).isNotNull());
        assertThat(accounts.findById("acc-1")).get()
                .satisfies(a -> {
                    assertThat(a.getType()).isEqualTo(AccountType.BANK);
                    assertThat(a.getBalance()).isEqualByComparingTo("1234.56");
                });
        assertThat(transactions.findByUserIdAndDateBetweenOrderByDateDesc(
                user.getId(), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .singleElement()
                .satisfies(t -> {
                    assertThat(t.getAmount()).isEqualByComparingTo("-45.90");
                    assertThat(t.getCategorySource()).isEqualTo(CategorySource.AI);
                });
        assertThat(rules.findByIdUserId(user.getId())).extracting(Rule::getCategory).containsExactly("Alimentação");
        assertThat(alerts.existsByUserIdAndKey(user.getId(), "assinatura:netflix")).isTrue();

        // Os enums precisam ser gravados com os mesmos valores que o frontend usa
        assertThat(jdbc.queryForObject("SELECT category_source FROM transactions WHERE id = 'tx-1'", String.class)).isEqualTo("ai");
        assertThat(jdbc.queryForObject("SELECT kind FROM alerts", String.class)).isEqualTo("assinatura");
        assertThat(jdbc.queryForObject("SELECT type FROM accounts", String.class)).isEqualTo("BANK");
    }
}
