package br.com.leme.demo;

import br.com.leme.MutableClock;
import br.com.leme.TestcontainersConfig;
import br.com.leme.config.TimeConfig;
import br.com.leme.pluggy.PluggyClient;
import br.com.leme.sync.SyncService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A demonstração de ponta a ponta: login sem senha, dados gerados no Postgres e as travas. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, DemoIntegrationTest.ClockConfig.class})
class DemoIntegrationTest {

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2026-12-15T15:00:00Z"), TimeConfig.ZONE);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired MutableClock clock;
    @Autowired SyncService syncService;
    @MockitoBean PluggyClient pluggy;

    @BeforeEach
    void setUp() {
        jdbc.execute("TRUNCATE users, spring_session CASCADE");
        clock.set(Instant.parse("2026-12-15T15:00:00Z"));
    }

    Cookie enterDemo() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Visitante"))
                .andExpect(jsonPath("$.demo").value(true))
                .andReturn();
        return result.getResponse().getCookie("LEME_SESSION");
    }

    int demoTransactions() {
        return jdbc.queryForObject("select count(*) from transactions t join users u on u.id = t.user_id where u.email = 'demo@leme.app'", Integer.class);
    }

    @Test
    void entersWithoutPasswordAndSeesFictionalData() throws Exception {
        Cookie session = enterDemo();

        mvc.perform(get("/api/me").cookie(session))
                .andExpect(jsonPath("$.demo").value(true))
                .andExpect(jsonPath("$.assistant").value(false)); // os testes rodam sem chave da Anthropic
        mvc.perform(get("/api/accounts").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/subscriptions").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name =~ /.*etflix.*/i)]").exists());
        assertThat(demoTransactions()).isGreaterThan(100);
        assertThat(jdbc.queryForList("select kind from alerts", String.class)).as("alertas gerados pelas regras")
                .contains("assinatura", "aumento", "gasto_alto");
    }

    @Test
    void cannotTouchBanksOrTelegram() throws Exception {
        Cookie session = enterDemo();

        mvc.perform(post("/api/sync").with(csrf()).cookie(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Indisponível na demonstração"));
        mvc.perform(post("/api/items").with(csrf()).cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":\"0f8c4a52-1111-4b6e-9a3c-123456789abc\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/items/" + DemoDataService.ITEM_NUBANK).with(csrf()).cookie(session))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/me/telegram").with(csrf()).cookie(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"chatId\":\"123\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(pluggy);
    }

    @Test
    void keepsTheDataDuringTheDayAndRenewsItTheNextDay() throws Exception {
        enterDemo();
        int firstCount = demoTransactions();
        // Uma mudança feita por um visitante (ex.: marcar alertas como lidos) sobrevive no mesmo dia
        jdbc.update("update alerts set read = true");

        enterDemo();
        assertThat(demoTransactions()).isEqualTo(firstCount);
        assertThat(jdbc.queryForObject("select count(*) from alerts where not read", Integer.class)).isZero();

        clock.advance(Duration.ofDays(1));
        enterDemo();
        assertThat(jdbc.queryForObject("select max(date) from transactions", LocalDate.class))
                .isBeforeOrEqualTo(LocalDate.of(2026, 12, 16));
        assertThat(jdbc.queryForObject("select count(*) from alerts where not read", Integer.class))
                .as("dados refeitos: alertas novos de novo").isPositive();
    }

    @Test
    void dailySyncSkipsTheDemo() throws Exception {
        enterDemo();
        jdbc.update("INSERT INTO users (id, name, email, password_hash) VALUES (900, 'Real', 'real@example.com', 'x')");
        jdbc.update("INSERT INTO items (id, user_id, label) VALUES ('item-real', 900, 'Itaú')");

        assertThat(syncService.usersWithConnections()).containsExactly(900);
    }
}
