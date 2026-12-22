package br.com.leme.chat;

import br.com.leme.ai.AiUnavailableException;
import br.com.leme.ai.AnthropicProperties;
import br.com.leme.demo.DemoGuard;
import br.com.leme.user.UserService;
import com.anthropic.client.AnthropicClient;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaContentBlock;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Chat com tool use: o Claude decide quais consultas fazer, o servidor executa e devolve
 * os resultados, e o ciclo se repete até ele responder em texto (no máximo 8 rodadas).
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    static final int MAX_HISTORY = 20;
    static final int MAX_MESSAGE_LENGTH = 4000;
    static final int MAX_ITERATIONS = 8;
    static final int MAX_TOOL_RESULT_LENGTH = 60_000;
    private static final long MAX_TOKENS = 4096;
    private static final Set<String> ROLES = Set.of("user", "assistant");

    static final String NO_ANSWER = "Não consegui formular uma resposta. Tente perguntar de outro jeito.";
    static final String TOO_MANY_STEPS = "Essa pergunta exigiu consultas demais. Pode reformular de um jeito mais específico?";
    static final String REFUSED = "Não posso ajudar com esse pedido. Posso responder sobre seus gastos, receitas, assinaturas e saldos.";

    private final ObjectProvider<AnthropicClient> client;
    private final AnthropicProperties properties;
    private final ChatTools tools;
    private final UserService users;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final DemoGuard demo;

    public ChatService(ObjectProvider<AnthropicClient> client, AnthropicProperties properties, ChatTools tools,
                       UserService users, ObjectMapper objectMapper, Clock clock, DemoGuard demo) {
        this.client = client;
        this.properties = properties;
        this.tools = tools;
        this.users = users;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.demo = demo;
    }

    public ChatResponse chat(Integer userId, List<ChatMessage> messages) {
        List<ChatMessage> history = sanitize(messages);
        if (history.isEmpty() || !history.getLast().role().equals("user")) {
            throw new IllegalArgumentException("Mensagem vazia");
        }
        AnthropicClient anthropic = client.getIfAvailable();
        if (anthropic == null) {
            throw new AiUnavailableException("O chat precisa da chave da Anthropic (ANTHROPIC_API_KEY) configurada no servidor.");
        }
        // Só conta depois de saber que a IA está disponível: uma pergunta que nem foi feita não gasta a cota
        demo.useChatQuota(userId);

        MessageCreateParams.Builder params = MessageCreateParams.builder()
                .model(properties.model())
                .maxTokens(MAX_TOKENS)
                .system(systemPrompt(users.me(userId).name()))
                // Consultas em várias etapas: esforço médio equilibra qualidade e tempo de resposta.
                .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.MEDIUM).build())
                // Se o modelo recusar por engano, a própria API tenta de novo com outro modelo.
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault();
        tools.definitions().forEach(params::addTool);
        for (ChatMessage message : history) {
            if (message.role().equals("user")) {
                params.addUserMessage(message.content());
            } else {
                params.addAssistantMessage(message.content());
            }
        }

        for (int i = 0; i < MAX_ITERATIONS; i++) {
            BetaMessage response = anthropic.beta().messages().create(params.build());
            BetaStopReason stopReason = response.stopReason().orElse(null);

            if (BetaStopReason.REFUSAL.equals(stopReason)) {
                return new ChatResponse(REFUSED);
            }
            if (!BetaStopReason.TOOL_USE.equals(stopReason)) {
                String text = textOf(response);
                return new ChatResponse(text.isBlank() ? NO_ANSWER : text);
            }

            // A resposta inteira volta ao histórico (inclusive blocos de raciocínio), sem edição.
            params.addMessage(response);
            List<BetaContentBlockParam> results = response.content().stream()
                    .flatMap(block -> block.toolUse().stream())
                    .map(toolUse -> runTool(userId, toolUse))
                    .toList();
            // Todos os resultados vão juntos, numa única mensagem do usuário.
            params.addUserMessageOfContentBlockParams(results);
        }
        return new ChatResponse(TOO_MANY_STEPS);
    }

    private BetaContentBlockParam runTool(Integer userId, BetaToolUseBlock toolUse) {
        BetaToolResultBlockParam.Builder result = BetaToolResultBlockParam.builder().toolUseId(toolUse.id());
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> input = toolUse._input().convert(Map.class);
            Object output = tools.execute(userId, toolUse.name(), input == null ? Map.of() : input);
            result.content(truncate(objectMapper.writeValueAsString(output)));
        } catch (IllegalArgumentException | JsonProcessingException e) {
            result.content(String.valueOf(e.getMessage())).isError(true);
        } catch (RuntimeException e) {
            log.warn("Ferramenta {} falhou", toolUse.name(), e);
            result.content("Erro ao consultar os dados.").isError(true);
        }
        return BetaContentBlockParam.ofToolResult(result.build());
    }

    /** Mesmo filtro do frontend: só user/assistant, sem vazias, cortadas em 4000 caracteres, últimas 20. */
    private static List<ChatMessage> sanitize(List<ChatMessage> messages) {
        List<ChatMessage> valid = new ArrayList<>();
        for (ChatMessage message : messages) {
            if (message == null || !ROLES.contains(message.role()) || message.content() == null || message.content().isBlank()) {
                continue;
            }
            String content = message.content().strip();
            valid.add(new ChatMessage(message.role(),
                    content.length() > MAX_MESSAGE_LENGTH ? content.substring(0, MAX_MESSAGE_LENGTH) : content));
        }
        List<ChatMessage> recent = new ArrayList<>(valid.subList(Math.max(0, valid.size() - MAX_HISTORY), valid.size()));
        // A conversa enviada à API começa sempre pelo usuário.
        while (!recent.isEmpty() && !recent.getFirst().role().equals("user")) {
            recent.removeFirst();
        }
        return recent;
    }

    private String systemPrompt(String userName) {
        return String.join("\n",
                "Você é o Leme, assistente financeiro pessoal de %s. Hoje é %s (fuso de São Paulo)."
                        .formatted(userName, LocalDate.now(clock)),
                "Responda em português do Brasil, de forma curta, direta e simpática, como uma conversa.",
                "Use as ferramentas para consultar os dados reais antes de afirmar qualquer número. Nunca invente valores.",
                "Formate dinheiro como R$ 1.234,56. Use listas curtas quando ajudar. Pode usar **negrito** para destacar.",
                "Ao comparar períodos, deixe claro quais datas usou. Transferências entre contas, investimentos e pagamento de fatura não são gastos.",
                "Quando fizer sentido, termine com uma sugestão prática e concreta (ex.: cancelar uma assinatura esquecida).");
    }

    private static String textOf(BetaMessage response) {
        return response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(text -> text.text())
                .collect(Collectors.joining("\n"))
                .strip();
    }

    private static String truncate(String json) {
        return json.length() <= MAX_TOOL_RESULT_LENGTH ? json : json.substring(0, MAX_TOOL_RESULT_LENGTH);
    }
}
