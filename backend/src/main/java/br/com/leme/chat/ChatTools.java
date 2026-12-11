package br.com.leme.chat;

import br.com.leme.account.AccountService;
import br.com.leme.chat.ChatQueries.Direction;
import br.com.leme.chat.ChatQueries.GroupBy;
import br.com.leme.chat.ChatQueries.SearchFilter;
import br.com.leme.insight.InsightService;
import br.com.leme.transaction.Categories;
import com.anthropic.core.JsonValue;
import com.anthropic.models.beta.messages.BetaTool;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * As ferramentas que o Claude pode chamar no chat: a definição (nome, descrição, JSON Schema)
 * e a execução. Tudo roda com o userId da sessão; o modelo nunca escolhe de quem são os dados.
 */
@Component
class ChatTools {

    static final String SEARCH = "buscar_transacoes";
    static final String SUMMARY = "resumo";
    static final String SUBSCRIPTIONS = "assinaturas";
    static final String BALANCES = "saldos";

    private static final int DEFAULT_LIMIT = 30;
    private static final int MAX_LIMIT = 100;
    private static final LocalDate BEGINNING = LocalDate.of(1900, 1, 1);

    private final ChatQueries queries;
    private final InsightService insights;
    private final AccountService accounts;
    private final Clock clock;

    ChatTools(ChatQueries queries, InsightService insights, AccountService accounts, Clock clock) {
        this.queries = queries;
        this.insights = insights;
        this.accounts = accounts;
        this.clock = clock;
    }

    List<BetaTool> definitions() {
        return List.of(
                tool(SEARCH,
                        "Busca transações do usuário. Valores negativos são saídas. Retorna até 'limite' itens, "
                                + "mais a soma (sum) e a contagem (count) de TODAS as que batem com o filtro.",
                        properties(
                                "de", Map.of("type", "string", "description", "Data inicial YYYY-MM-DD"),
                                "ate", Map.of("type", "string", "description", "Data final YYYY-MM-DD (inclusiva)"),
                                "categoria", Map.of("type", "string", "enum", Categories.ALL),
                                "texto", Map.of("type", "string",
                                        "description", "Trecho da descrição ou do estabelecimento (ex.: 'ifood', 'uber')"),
                                "tipo", Map.of("type", "string", "enum", List.of("saida", "entrada")),
                                "limite", Map.of("type", "integer",
                                        "description", "Máximo de itens listados (padrão 30, máx. 100)")),
                        List.of()),
                tool(SUMMARY,
                        "Soma gastos (saídas) ou entradas agrupados por categoria, mês ou estabelecimento no período. "
                                + "Ignora transferências, investimentos e pagamento de fatura.",
                        properties(
                                "de", Map.of("type", "string", "description", "Data inicial YYYY-MM-DD"),
                                "ate", Map.of("type", "string", "description", "Data final YYYY-MM-DD (inclusiva)"),
                                "agrupar_por", Map.of("type", "string", "enum", List.of("categoria", "mes", "estabelecimento")),
                                "tipo", Map.of("type", "string", "enum", List.of("saida", "entrada"),
                                        "description", "Padrão: saida")),
                        List.of("de", "ate", "agrupar_por")),
                tool(SUBSCRIPTIONS,
                        "Lista cobranças recorrentes mensais detectadas (ativas e inativas), com valor e próxima data prevista.",
                        properties(), List.of()),
                tool(BALANCES,
                        "Saldos atuais das contas e uso dos cartões de crédito.",
                        properties(), List.of()));
    }

    /**
     * Executa a ferramenta pedida. Entrada inválida vira IllegalArgumentException, que o
     * ChatService devolve ao modelo como tool_result com is_error: ele lê o erro e corrige.
     */
    Object execute(Integer userId, String name, Map<String, Object> input) {
        LocalDate today = LocalDate.now(clock);
        return switch (name) {
            case SEARCH -> queries.search(userId, new SearchFilter(
                    date(input, "de", BEGINNING),
                    date(input, "ate", today),
                    category(input),
                    text(input, "texto"),
                    direction(input, null),
                    limit(input)));
            case SUMMARY -> queries.summary(userId,
                    date(input, "de", today),
                    date(input, "ate", today),
                    groupBy(input),
                    direction(input, Direction.OUT));
            case SUBSCRIPTIONS -> insights.subscriptions(userId);
            case BALANCES -> accounts.accounts(userId);
            default -> throw new IllegalArgumentException("Ferramenta desconhecida: " + name);
        };
    }

    private static String text(Map<String, Object> input, String key) {
        return input.get(key) instanceof String value && !value.isBlank() ? value.trim() : null;
    }

    private static LocalDate date(Map<String, Object> input, String key, LocalDate fallback) {
        String value = text(input, key);
        if (value == null) {
            return fallback;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data inválida em '%s': %s (use YYYY-MM-DD)".formatted(key, value));
        }
    }

    private static String category(Map<String, Object> input) {
        String category = text(input, "categoria");
        if (category != null && !Categories.isValid(category)) {
            throw new IllegalArgumentException("Categoria inexistente: " + category);
        }
        return category;
    }

    private static Direction direction(Map<String, Object> input, Direction fallback) {
        String type = text(input, "tipo");
        if (type == null) {
            return fallback;
        }
        return switch (type) {
            case "saida" -> Direction.OUT;
            case "entrada" -> Direction.IN;
            default -> throw new IllegalArgumentException("tipo deve ser 'saida' ou 'entrada'");
        };
    }

    private static GroupBy groupBy(Map<String, Object> input) {
        String value = text(input, "agrupar_por");
        if (value == null) {
            throw new IllegalArgumentException("agrupar_por é obrigatório");
        }
        return switch (value) {
            case "categoria" -> GroupBy.CATEGORY;
            case "mes" -> GroupBy.MONTH;
            case "estabelecimento" -> GroupBy.MERCHANT;
            default -> throw new IllegalArgumentException("agrupar_por deve ser 'categoria', 'mes' ou 'estabelecimento'");
        };
    }

    private static int limit(Map<String, Object> input) {
        int limit = input.get("limite") instanceof Number number ? number.intValue() : DEFAULT_LIMIT;
        return limit < 1 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
    }

    private static BetaTool tool(String name, String description, Map<String, Object> properties, List<String> required) {
        BetaTool.InputSchema.Properties.Builder props = BetaTool.InputSchema.Properties.builder();
        properties.forEach((key, schema) -> props.putAdditionalProperty(key, JsonValue.from(schema)));
        return BetaTool.builder()
                .name(name)
                .description(description)
                .inputSchema(BetaTool.InputSchema.builder()
                        .properties(props.build())
                        .required(required)
                        .build())
                .build();
    }

    /** Mantém a ordem das propriedades no schema (Map.of não garante ordem). */
    private static Map<String, Object> properties(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }
}
