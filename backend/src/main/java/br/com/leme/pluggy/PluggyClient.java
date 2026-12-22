package br.com.leme.pluggy;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente mínimo da API da Pluggy (https://docs.pluggy.ai). */
@Component
public class PluggyClient {

    /** A chave da API vale 2 horas; renovamos antes disso. */
    private static final Duration API_KEY_TTL = Duration.ofMinutes(90);
    // Trava de segurança contra um cursor em loop. Alta porque o tamanho da página é decidido pela Pluggy.
    private static final int DEFAULT_MAX_PAGES = 300;

    private final RestClient restClient;
    private final PluggyProperties properties;
    private final Clock clock;

    private String apiKey;
    private Instant apiKeyExpiresAt = Instant.MIN;

    public PluggyClient(RestClient.Builder builder, PluggyProperties properties, Clock clock) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
        this.properties = properties;
        this.clock = clock;
    }

    public PluggyItem getItem(String itemId) {
        return get(uri("/items/{id}", Map.of("id", itemId)), new ParameterizedTypeReference<>() {});
    }

    public List<PluggyAccount> listAccounts(String itemId) {
        URI uri = UriComponentsBuilder.fromUriString(properties.baseUrl())
                .path("/accounts")
                .queryParam("itemId", itemId)
                .build()
                .encode()
                .toUri();
        PluggyPage<PluggyAccount> page = get(uri, new ParameterizedTypeReference<>() {});
        return page.results();
    }

    public List<PluggyTransaction> listTransactions(String accountId, LocalDate from, LocalDate to) {
        return listTransactions(accountId, from, to, DEFAULT_MAX_PAGES);
    }

    /**
     * GET /v2/transactions com paginação por cursor. O campo "next" vem como query string pronta
     * e é anexado exatamente como veio: re-encodar quebraria o cursor em base64.
     */
    public List<PluggyTransaction> listTransactions(String accountId, LocalDate from, LocalDate to, int maxPages) {
        String firstQuery = UriComponentsBuilder.newInstance()
                .queryParam("accountId", accountId)
                .queryParam("dateFrom", from)
                .queryParam("dateTo", to)
                // Sem pageSize: o /v2/transactions recusa esse parâmetro (400 INVALID_PARAMETERS); o tamanho da página é da Pluggy
                .build()
                .encode()
                .toUriString();

        List<PluggyTransaction> all = new ArrayList<>();
        String query = firstQuery;
        for (int page = 0; query != null && page < maxPages; page++) {
            URI uri = URI.create(properties.baseUrl() + "/v2/transactions" + query);
            PluggyPage<PluggyTransaction> result = get(uri, new ParameterizedTypeReference<>() {});
            all.addAll(result.results());
            query = normalizeNext(result.next());
        }
        return all;
    }

    /** Aceita "?a=1&b=2", "a=1" ou uma URL completa, e devolve sempre "?..." sem tocar no conteúdo. */
    static String normalizeNext(String next) {
        if (next == null || next.isBlank()) {
            return null;
        }
        if (next.startsWith("?")) {
            return next;
        }
        int questionMark = next.lastIndexOf('?');
        return "?" + (questionMark >= 0 ? next.substring(questionMark + 1) : next);
    }

    private URI uri(String path, Map<String, ?> variables) {
        return UriComponentsBuilder.fromUriString(properties.baseUrl()).path(path).buildAndExpand(variables).encode().toUri();
    }

    private <T> T get(URI uri, ParameterizedTypeReference<T> type) {
        try {
            return restClient.get()
                    .uri(uri)
                    .header("X-API-KEY", apiKey())
                    .retrieve()
                    .body(type);
        } catch (RestClientResponseException e) {
            throw new PluggyException("Pluggy %s falhou (%d): %s"
                    .formatted(uri.getPath(), e.getStatusCode().value(), e.getResponseBodyAsString()), e.getStatusCode().value(), e);
        }
    }

    private synchronized String apiKey() {
        Instant now = clock.instant();
        if (apiKey != null && now.isBefore(apiKeyExpiresAt)) {
            return apiKey;
        }
        if (isBlank(properties.clientId()) || isBlank(properties.clientSecret())) {
            throw new PluggyException("PLUGGY_CLIENT_ID/PLUGGY_CLIENT_SECRET não configurados");
        }
        try {
            AuthResponse response = restClient.post()
                    .uri("/auth")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new AuthRequest(properties.clientId(), properties.clientSecret()))
                    .retrieve()
                    .body(AuthResponse.class);
            apiKey = response.apiKey();
            apiKeyExpiresAt = now.plus(API_KEY_TTL);
            return apiKey;
        } catch (RestClientResponseException e) {
            throw new PluggyException("Pluggy /auth falhou (%d): %s"
                    .formatted(e.getStatusCode().value(), e.getResponseBodyAsString()), e.getStatusCode().value(), e);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record AuthRequest(String clientId, String clientSecret) {
    }

    private record AuthResponse(String apiKey) {
    }
}
