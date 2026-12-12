package br.com.leme.api;

import br.com.leme.MutableClock;
import br.com.leme.TestcontainersConfig;
import br.com.leme.auth.AuthenticatedUser;
import br.com.leme.config.TimeConfig;
import br.com.leme.pluggy.PluggyClient;
import br.com.leme.pluggy.PluggyException;
import br.com.leme.pluggy.PluggyItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Testa a API de ponta a ponta: HTTP, segurança, validação, services, SQL e Postgres reais. Só a Pluggy é simulada. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, ApiIntegrationTest.FixedClockConfig.class})
class ApiIntegrationTest {

    /** 15/12/2026, meio-dia em Brasília. */
    static final Instant NOW = Instant.parse("2026-12-15T15:00:00Z");

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(NOW, TimeConfig.ZONE);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean PluggyClient pluggy;

    @BeforeEach
    void seed() {
        reset(pluggy); // garante que nenhum stub de outro teste sobreviva (inclusive entre classes @Nested)
        jdbc.execute("TRUNCATE users CASCADE");
        jdbc.update("INSERT INTO users (id, name, email, password_hash) VALUES (1, 'Matheus Silva', 'm@example.com', 'x'), (2, 'Outra', 'o@example.com', 'x')");
        jdbc.update("INSERT INTO items (id, user_id, label, created_at) VALUES ('item-1', 1, 'Nubank', now()), ('item-2', 2, 'Itaú', now())");
        jdbc.update("""
                INSERT INTO accounts (id, item_id, user_id, name, type, balance) VALUES
                  ('acc-bank', 'item-1', 1, 'Conta', 'BANK', 1000),
                  ('acc-card', 'item-1', 1, 'Cartão', 'CREDIT', 500),
                  ('acc-other', 'item-2', 2, 'Conta', 'BANK', 9999)""");
        tx("t1", "acc-bank", 1, "2026-12-02", "IFOOD *RESTAURANTE", "-50", "Alimentação", "ai");
        tx("t2", "acc-bank", 1, "2026-12-03", "SALARIO EMPRESA", "5000", "Salário", "pluggy");
        tx("t3", "acc-bank", 1, "2026-12-04", "TED CORRETORA", "-2000", "Investimentos", "pluggy");
        tx("t4", "acc-card", 1, "2026-12-05", "MERCADO EXTRA", "-150", "Mercado", "pluggy");
        tx("t5", "acc-card", 1, "2026-12-06", "IFOOD *LANCHE", "-30", null, null);
        tx("t6", "acc-card", 1, "2026-11-10", "IFOOD *RESTAURANTE", "-40", "Outros", "pluggy");
        tx("t7", "acc-card", 1, "2026-11-20", "IFOOD *RESTAURANTE", "-45", "Lazer", "user");
        tx("t8", "acc-card", 1, "2026-11-05", "MERCADO EXTRA", "-100", "Mercado", "pluggy");
        tx("t9", "acc-bank", 1, "2026-11-03", "SALARIO EMPRESA", "5000", "Salário", "pluggy");
        tx("x1", "acc-other", 2, "2026-12-02", "IFOOD *RESTAURANTE", "-999", "Outros", "pluggy");
    }

    void tx(String id, String account, int user, String date, String description, String amount, String category, String source) {
        jdbc.update("""
                INSERT INTO transactions (id, user_id, account_id, date, description, amount, category, category_source)
                VALUES (?, ?, ?, ?::date, ?, ?::numeric, ?, ?)""", id, user, account, date, description, amount, category, source);
    }

    /** Requisição como se o usuário estivesse logado, já com o token CSRF. */
    static MockHttpServletRequestBuilder as(int userId, MockHttpServletRequestBuilder request) {
        return request.with(user(new AuthenticatedUser(userId, "Teste", "user" + userId + "@example.com", null))).with(csrf());
    }

    @Test
    void requiresAUser() throws Exception {
        mvc.perform(get("/api/overview"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Não autenticado"));
    }

    /** O health check da plataforma de deploy é público e não expõe detalhes. */
    @Test
    void healthCheckIsPublic() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    }

    /** Neste contexto não há chave da Anthropic: o app funciona, só o chat fica indisponível. */
    @Test
    void chatWithoutApiKeyIsUnavailable() throws Exception {
        mvc.perform(as(1, post("/api/chat")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messages\": [{\"role\": \"user\", \"content\": \"Oi\"}]}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("IA indisponível"));
    }

    @Nested
    class Overview {

        @Test
        void summarizesTheCurrentMonth() throws Exception {
            mvc.perform(as(1, get("/api/overview")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.month").value("2026-12"))
                    .andExpect(jsonPath("$.currentMonth").value(true))
                    .andExpect(jsonPath("$.cash").value(1000))
                    .andExpect(jsonPath("$.cardBill").value(500))
                    // 50 + 150 + 30: o investimento de 2.000 não conta como gasto
                    .andExpect(jsonPath("$.totals.spent").value(230))
                    .andExpect(jsonPath("$.totals.income").value(5000))
                    // Novembro só até o dia 15 (40 + 100); a compra do dia 20 fica de fora
                    .andExpect(jsonPath("$.previousTotals.spent").value(140))
                    .andExpect(jsonPath("$.spentChangePercent").value(closeTo(64.28, 0.01)))
                    .andExpect(jsonPath("$.categories[0].category").value("Mercado"))
                    .andExpect(jsonPath("$.categories[0].total").value(150))
                    .andExpect(jsonPath("$.categories[2].category").value("Outros"))
                    .andExpect(jsonPath("$.lastMonths", hasSize(6)))
                    .andExpect(jsonPath("$.lastMonths[0].month").value("2026-07"))
                    .andExpect(jsonPath("$.lastMonths[0].spent").value(0))
                    .andExpect(jsonPath("$.lastMonths[4].spent").value(185))
                    .andExpect(jsonPath("$.recentTransactions", hasSize(8)))
                    .andExpect(jsonPath("$.recentTransactions[0].id").value("t5"))
                    .andExpect(jsonPath("$.recentTransactions[0].accountName").value("Cartão"));
        }

        @Test
        void comparesPastMonthsWithTheWholePreviousMonth() throws Exception {
            mvc.perform(as(1, get("/api/overview").param("month", "2026-11")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.currentMonth").value(false))
                    .andExpect(jsonPath("$.totals.spent").value(185))
                    .andExpect(jsonPath("$.spentChangePercent").doesNotExist());
        }

        @Test
        void rejectsInvalidMonth() throws Exception {
            mvc.perform(as(1, get("/api/overview").param("month", "2026-13")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("Valor inválido para 'month'."));
        }
    }

    @Nested
    class Transactions {

        @Test
        void searchesByText() throws Exception {
            mvc.perform(as(1, get("/api/transactions").param("q", "ifood")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.contains("t5", "t1", "t7", "t6")));
        }

        @Test
        void treatsLikeWildcardsAsText() throws Exception {
            mvc.perform(as(1, get("/api/transactions").param("q", "%")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        void filtersByCategoryAndPeriod() throws Exception {
            mvc.perform(as(1, get("/api/transactions")
                            .param("category", "Mercado").param("from", "2026-12-01").param("to", "2027-01-01")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.contains("t4")));
        }

        @Test
        void validatesParameters() throws Exception {
            mvc.perform(as(1, get("/api/transactions").param("limit", "1000")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.limit").value("O limite máximo é 500."));
            mvc.perform(as(1, get("/api/transactions").param("category", "Inventada")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("Categoria desconhecida: Inventada"));
            mvc.perform(as(1, get("/api/transactions").param("from", "2026-12-10").param("to", "2026-12-01")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void neverShowsOtherUsersData() throws Exception {
            mvc.perform(as(2, get("/api/transactions")))
                    .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.contains("x1")));
        }

        @Test
        void changesCategoryAndRemembersForSimilarTransactions() throws Exception {
            mvc.perform(as(1, patch("/api/transactions/t1/category"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"category\":\"Alimentação\",\"remember\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.appliedToOthers").value(1));

            assertThat(categoryOf("t1")).isEqualTo("Alimentação/user");
            assertThat(categoryOf("t6")).as("mesma descrição, categorizada pela Pluggy").isEqualTo("Alimentação/rule");
            assertThat(categoryOf("t7")).as("corrigida à mão antes: não muda").isEqualTo("Lazer/user");
            assertThat(categoryOf("x1")).as("outro usuário: não muda").isEqualTo("Outros/pluggy");
            assertThat(jdbc.queryForObject("SELECT category FROM rules WHERE user_id = 1 AND key = 'ifood restaurante'", String.class))
                    .isEqualTo("Alimentação");
        }

        @Test
        void changesOnlyOneTransactionWithoutRemember() throws Exception {
            mvc.perform(as(1, patch("/api/transactions/t1/category"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"category\":\"Lazer\",\"remember\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.appliedToOthers").value(0));
            assertThat(categoryOf("t6")).isEqualTo("Outros/pluggy");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM rules", Integer.class)).isZero();
        }

        @Test
        void rejectsInvalidCategoryChanges() throws Exception {
            mvc.perform(as(1, patch("/api/transactions/t1/category"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"category\":\"\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.category").value("Informe a categoria."));
            mvc.perform(as(1, patch("/api/transactions/t1/category"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"category\":\"Inventada\"}"))
                    .andExpect(status().isBadRequest());
            mvc.perform(as(1, patch("/api/transactions/t1/category"))
                            .contentType(MediaType.APPLICATION_JSON).content("não é json"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void cannotChangeAnotherUsersTransaction() throws Exception {
            mvc.perform(as(1, patch("/api/transactions/x1/category"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"category\":\"Lazer\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value("Transação não encontrada."));
            assertThat(categoryOf("x1")).isEqualTo("Outros/pluggy");
        }

        String categoryOf(String id) {
            return jdbc.queryForObject("SELECT category || '/' || category_source FROM transactions WHERE id = ?", String.class, id);
        }
    }

    @Nested
    class Alerts {

        @BeforeEach
        void alerts() {
            jdbc.update("""
                    INSERT INTO alerts (user_id, key, kind, title, body) VALUES
                      (1, 'sub:netflix', 'assinatura', 'Nova cobrança recorrente: Netflix', '...'),
                      (1, 'dup:a:b', 'duplicada', 'Possível cobrança duplicada', '...'),
                      (2, 'dup:c:d', 'duplicada', 'De outro usuário', '...')""");
        }

        @Test
        void listsCountsAndMarksAsRead() throws Exception {
            mvc.perform(as(1, get("/api/alerts")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[*].kind").value(org.hamcrest.Matchers.containsInAnyOrder("assinatura", "duplicada")));
            mvc.perform(as(1, get("/api/alerts/unread-count"))).andExpect(jsonPath("$.count").value(2));

            mvc.perform(as(1, post("/api/alerts/read-all"))).andExpect(status().isNoContent());

            mvc.perform(as(1, get("/api/alerts/unread-count"))).andExpect(jsonPath("$.count").value(0));
            mvc.perform(as(2, get("/api/alerts/unread-count"))).andExpect(jsonPath("$.count").value(1));
        }
    }

    @Nested
    class Settings {

        static final String NEW_ITEM = "0f8c4a52-1111-4b6e-9a3c-123456789abc";

        @Test
        void addsAConnectionNamedAfterTheBank() throws Exception {
            when(pluggy.getItem(NEW_ITEM)).thenReturn(new PluggyItem(NEW_ITEM, "UPDATED", new PluggyItem.Connector("Inter"), null));

            mvc.perform(as(1, post("/api/items")).contentType(MediaType.APPLICATION_JSON).content("{\"itemId\":\"" + NEW_ITEM + "\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.label").value("Inter"));
            mvc.perform(as(1, get("/api/items"))).andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        void validatesTheItemId() throws Exception {
            mvc.perform(as(1, post("/api/items")).contentType(MediaType.APPLICATION_JSON).content("{\"itemId\":\"123\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.itemId").value("O ID do item deve ser um UUID (36 caracteres)."));
        }

        @Test
        void explainsWhenPluggyDoesNotKnowTheItem() throws Exception {
            doThrow(new PluggyException("Pluggy /items falhou (404)", 404, null)).when(pluggy).getItem(NEW_ITEM);

            mvc.perform(as(1, post("/api/items")).contentType(MediaType.APPLICATION_JSON).content("{\"itemId\":\"" + NEW_ITEM + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("A Pluggy não encontrou esse item. Confira o ID no Meu Pluggy."));
        }

        @Test
        void reportsPluggyOutageAsBadGateway() throws Exception {
            doThrow(new PluggyException("Pluggy /items falhou (503)", 503, null)).when(pluggy).getItem(NEW_ITEM);

            mvc.perform(as(1, post("/api/items")).contentType(MediaType.APPLICATION_JSON).content("{\"itemId\":\"" + NEW_ITEM + "\"}"))
                    .andExpect(status().isBadGateway());
        }

        @Test
        void removesAConnectionWithItsData() throws Exception {
            mvc.perform(as(1, delete("/api/items/item-1"))).andExpect(status().isNoContent());

            assertThat(jdbc.queryForObject("SELECT count(*) FROM transactions WHERE user_id = 1", Integer.class)).isZero();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM transactions WHERE user_id = 2", Integer.class)).isEqualTo(1);
            mvc.perform(as(1, delete("/api/items/item-1"))).andExpect(status().isNotFound());
        }

        @Test
        void cannotRemoveAnotherUsersConnection() throws Exception {
            mvc.perform(as(1, delete("/api/items/item-2"))).andExpect(status().isNotFound());
            assertThat(jdbc.queryForObject("SELECT count(*) FROM items WHERE id = 'item-2'", Integer.class)).isEqualTo(1);
        }

        @Test
        void savesTheTelegramChat() throws Exception {
            mvc.perform(as(1, put("/api/me/telegram")).contentType(MediaType.APPLICATION_JSON).content("{\"chatId\":\"abc\"}"))
                    .andExpect(status().isBadRequest());
            mvc.perform(as(1, put("/api/me/telegram")).contentType(MediaType.APPLICATION_JSON).content("{\"chatId\":\"123456\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.telegramChatId").value("123456"));
            mvc.perform(as(1, get("/api/me")))
                    .andExpect(jsonPath("$.name").value("Matheus Silva"))
                    .andExpect(jsonPath("$.telegramChatId").value("123456"));
        }

        @Test
        void syncReportsBankErrorsInTheBody() throws Exception {
            when(pluggy.listAccounts("item-1")).thenThrow(new PluggyException("Pluggy /accounts falhou (500): fora do ar"));

            mvc.perform(as(1, post("/api/sync")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.errors[0]").value("item-1: Pluggy /accounts falhou (500): fora do ar"));
        }

        @Test
        void listsTheCategories() throws Exception {
            mvc.perform(as(1, get("/api/categories")))
                    .andExpect(jsonPath("$", hasSize(20)))
                    .andExpect(jsonPath("$[0]").value("Alimentação"));
        }
    }
}
