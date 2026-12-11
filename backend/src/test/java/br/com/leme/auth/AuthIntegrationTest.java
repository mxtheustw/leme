package br.com.leme.auth;

import br.com.leme.TestcontainersConfig;
import br.com.leme.user.UserService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class AuthIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserService userService;

    @BeforeEach
    void setUp() {
        jdbc.execute("TRUNCATE users, spring_session CASCADE");
        userService.createOrUpdate("Matheus Silva", "Matheus@Example.com", "senha-forte-123");
    }

    /** O cookie de sessão que o navegador guardaria depois do login. */
    static Cookie sessionCookie(MvcResult result) {
        Cookie cookie = result.getResponse().getCookie("LEME_SESSION");
        assertThat(cookie).as("cookie de sessão").isNotNull();
        return cookie;
    }

    MvcResult login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andReturn();
    }

    @Test
    void logsInAndUsesTheSession() throws Exception {
        MvcResult result = login("matheus@example.com", "senha-forte-123");
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentAsString()).contains("\"name\":\"Matheus Silva\"").doesNotContain("password");

        Cookie session = sessionCookie(result);
        assertThat(session.isHttpOnly()).as("JavaScript não lê o cookie de sessão").isTrue();
        mvc.perform(get("/api/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("matheus@example.com"));
    }

    @Test
    void ignoresCaseAndSpacesInTheEmail() throws Exception {
        assertThat(login("MATHEUS@Example.COM", "senha-forte-123").getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void sameAnswerForWrongPasswordAndUnknownEmail() throws Exception {
        for (MvcResult result : new MvcResult[]{
                login("matheus@example.com", "senha-errada"),
                login("ninguem@example.com", "senha-forte-123")}) {
            assertThat(result.getResponse().getStatus()).isEqualTo(401);
            assertThat(result.getResponse().getContentAsString()).contains("E-mail ou senha incorretos.");
        }
    }

    @Test
    void validatesTheLoginBody() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nao-e-email\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("E-mail inválido."))
                .andExpect(jsonPath("$.errors.password").value("Informe a senha."));
    }

    @Test
    void changesTheSessionIdOnLogin() throws Exception {
        Cookie before = sessionCookie(login("matheus@example.com", "senha-forte-123"));

        MvcResult result = mvc.perform(post("/api/auth/login").cookie(before).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"matheus@example.com\",\"password\":\"senha-forte-123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie after = sessionCookie(result);

        assertThat(after.getValue()).isNotEqualTo(before.getValue());
        mvc.perform(get("/api/me").cookie(before)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").cookie(after)).andExpect(status().isOk());
    }

    @Test
    void upgradesLegacyScryptPasswordsToBcrypt() throws Exception {
        jdbc.update("UPDATE users SET password_hash = ? WHERE email = 'matheus@example.com'",
                LegacyScryptPasswordEncoderTest.NODE_HASH);

        assertThat(login("matheus@example.com", "senha-forte-123").getResponse().getStatus()).isEqualTo(200);

        assertThat(jdbc.queryForObject("SELECT password_hash FROM users WHERE email = 'matheus@example.com'", String.class))
                .startsWith("{bcrypt}$2a$");
        assertThat(login("matheus@example.com", "senha-forte-123").getResponse().getStatus())
                .as("continua entrando com a mesma senha depois da conversão").isEqualTo(200);
    }

    @Test
    void storesPasswordsWithBcrypt() {
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE email = 'matheus@example.com'", String.class);
        assertThat(hash).startsWith("{bcrypt}$2a$").doesNotContain("senha-forte-123");
    }

    @Test
    void protectsTheApi() throws Exception {
        mvc.perform(get("/api/overview"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Não autenticado"));
    }

    @Test
    void requiresCsrfTokenForChanges() throws Exception {
        Cookie session = sessionCookie(login("matheus@example.com", "senha-forte-123"));

        mvc.perform(post("/api/alerts/read-all").cookie(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Acesso negado"));
        mvc.perform(post("/api/alerts/read-all").cookie(session).with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void providesTheCsrfTokenAsCookieAndJson() throws Exception {
        MvcResult result = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(cookie().httpOnly("XSRF-TOKEN", false))
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");

        // O fluxo real do navegador: devolve o cookie e o mesmo valor no header
        mvc.perform(post("/api/auth/login").cookie(cookie).header("X-XSRF-TOKEN", cookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"matheus@example.com\",\"password\":\"senha-forte-123\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        Cookie session = sessionCookie(login("matheus@example.com", "senha-forte-123"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM spring_session", Integer.class)).isEqualTo(1);

        mvc.perform(post("/api/auth/logout").cookie(session).with(csrf())).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM spring_session", Integer.class))
                .as("sessão apagada do banco: logout vale na hora").isZero();
        mvc.perform(get("/api/me").cookie(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void createOrUpdateValidatesAndUpdatesExistingUsers() throws Exception {
        assertThatThrownBy(() -> userService.createOrUpdate("X", "x@example.com", "curta"))
                .hasMessage("Use uma senha com pelo menos 8 caracteres.");

        userService.createOrUpdate("Matheus S.", "matheus@example.com", "outra-senha-456");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(1);
        assertThat(login("matheus@example.com", "senha-forte-123").getResponse().getStatus()).isEqualTo(401);
        assertThat(login("matheus@example.com", "outra-senha-456").getResponse().getStatus()).isEqualTo(200);
    }
}
