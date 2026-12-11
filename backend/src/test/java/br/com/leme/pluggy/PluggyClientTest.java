package br.com.leme.pluggy;

import br.com.leme.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PluggyClientTest {

    private static final String BASE = "https://api.pluggy.test";
    private static final PluggyProperties PROPERTIES = new PluggyProperties(BASE, "client-id", "client-secret");

    private MockRestServiceServer server;
    private MutableClock clock;
    private PluggyClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        clock = new MutableClock(Instant.parse("2026-12-11T12:00:00Z"), ZoneOffset.UTC);
        client = new PluggyClient(builder, PROPERTIES, clock);
    }

    @Test
    void authenticatesOnceAndReusesTheApiKey() {
        expectAuth("key-1");
        server.expect(once(), requestTo(BASE + "/accounts?itemId=item-1"))
                .andExpect(header("X-API-KEY", "key-1"))
                .andRespond(json("{\"results\":[{\"id\":\"acc-1\",\"type\":\"BANK\",\"name\":\"Conta\",\"balance\":10.5}]}"));
        server.expect(once(), requestTo(BASE + "/items/item-1"))
                .andExpect(header("X-API-KEY", "key-1"))
                .andRespond(json("{\"id\":\"item-1\",\"status\":\"UPDATED\",\"connector\":{\"name\":\"Nubank\"}}"));

        assertThat(client.listAccounts("item-1")).singleElement()
                .satisfies(account -> assertThat(account.balance()).isEqualByComparingTo("10.5"));
        assertThat(client.getItem("item-1").connector().name()).isEqualTo("Nubank");
        server.verify();
    }

    @Test
    void renewsTheApiKeyAfter90Minutes() {
        expectAuth("key-1");
        server.expect(requestTo(BASE + "/items/item-1")).andExpect(header("X-API-KEY", "key-1"))
                .andRespond(json("{\"id\":\"item-1\"}"));
        expectAuth("key-2");
        server.expect(requestTo(BASE + "/items/item-1")).andExpect(header("X-API-KEY", "key-2"))
                .andRespond(json("{\"id\":\"item-1\"}"));

        client.getItem("item-1");
        clock.advance(Duration.ofMinutes(91));
        client.getItem("item-1");
        server.verify();
    }

    @Test
    void followsTheCursorExactlyAsReceived() {
        // Cursor em base64 com caracteres já codificados: não pode ser re-encodado
        String cursor = "?accountId=acc-1&after=YWJj%2FZGVm%3D%3D";
        expectAuth("key-1");
        server.expect(requestTo(BASE + "/v2/transactions?accountId=acc-1&dateFrom=2025-12-11&dateTo=2026-12-11&pageSize=500"))
                .andRespond(json("{\"results\":[" + tx("tx-1") + "],\"next\":\"" + cursor + "\"}"));
        server.expect(requestTo(BASE + "/v2/transactions" + cursor))
                .andRespond(json("{\"results\":[" + tx("tx-2") + "],\"next\":null}"));

        var transactions = client.listTransactions("acc-1", LocalDate.parse("2025-12-11"), LocalDate.parse("2026-12-11"));

        assertThat(transactions).extracting(PluggyTransaction::id).containsExactly("tx-1", "tx-2");
        server.verify();
    }

    @Test
    void stopsAtTheMaximumNumberOfPages() {
        expectAuth("key-1");
        server.expect(requestTo(BASE + "/v2/transactions?accountId=acc-1&dateFrom=2026-12-01&dateTo=2026-12-11&pageSize=500"))
                .andRespond(json("{\"results\":[" + tx("tx-1") + "],\"next\":\"?after=abc\"}"));

        var transactions = client.listTransactions("acc-1", LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-11"), 1);

        assertThat(transactions).hasSize(1);
        server.verify();
    }

    @Test
    void normalizesTheNextCursorWithoutChangingIt() {
        assertThat(PluggyClient.normalizeNext("?a=1&b=%3D")).isEqualTo("?a=1&b=%3D");
        assertThat(PluggyClient.normalizeNext("a=1")).isEqualTo("?a=1");
        assertThat(PluggyClient.normalizeNext("https://api.pluggy.ai/v2/transactions?after=x%2B")).isEqualTo("?after=x%2B");
        assertThat(PluggyClient.normalizeNext(null)).isNull();
        assertThat(PluggyClient.normalizeNext("")).isNull();
    }

    @Test
    void wrapsHttpErrorsWithStatusAndBody() {
        expectAuth("key-1");
        server.expect(requestTo(BASE + "/items/item-1"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR).body("erro interno"));

        assertThatThrownBy(() -> client.getItem("item-1"))
                .isInstanceOf(PluggyException.class)
                .hasMessageContaining("/items/item-1")
                .hasMessageContaining("500")
                .hasMessageContaining("erro interno");
    }

    @Test
    void failsClearlyWithoutCredentials() {
        RestClient.Builder builder = RestClient.builder();
        PluggyClient withoutCredentials = new PluggyClient(builder, new PluggyProperties(BASE, "", null), clock);

        assertThatThrownBy(() -> withoutCredentials.getItem("item-1"))
                .isInstanceOf(PluggyException.class)
                .hasMessageContaining("não configurados");
    }

    private void expectAuth(String apiKey) {
        server.expect(once(), requestTo(BASE + "/auth"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"clientId\":\"client-id\",\"clientSecret\":\"client-secret\"}"))
                .andRespond(json("{\"apiKey\":\"" + apiKey + "\"}"));
    }

    private static org.springframework.test.web.client.ResponseCreator json(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }

    private static String tx(String id) {
        return """
                {"id":"%s","accountId":"acc-1","description":"Compra","amount":10,"date":"2026-12-01T03:00:00.000Z","type":"DEBIT"}
                """.formatted(id).strip();
    }
}
