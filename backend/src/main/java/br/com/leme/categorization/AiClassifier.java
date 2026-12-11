package br.com.leme.categorization;

import br.com.leme.ai.AnthropicProperties;
import br.com.leme.transaction.Categories;
import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.anthropic.models.messages.StructuredOutputConfig;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Pede ao Claude a categoria de um lote de transações. */
@Component
class AiClassifier {

    private static final long MAX_TOKENS = 8000;

    private static final String SYSTEM_PROMPT = String.join("\n",
            "Você classifica transações bancárias brasileiras em categorias.",
            "Valor negativo é saída de dinheiro; positivo é entrada.",
            "Use exatamente uma destas categorias: " + String.join(", ", Categories.ALL) + ".",
            "Pagamento de fatura de cartão é 'Pagamento de fatura'.",
            "Pix/TED entre contas da mesma pessoa, ou para pessoas físicas sem outro contexto, é 'Transferências'.",
            "Aplicações e resgates são 'Investimentos'.",
            "Streaming, apps e serviços digitais por assinatura são 'Assinaturas'.",
            "Responda com um item por transação recebida, usando o id exato de cada uma.");

    /** Formato da resposta: o SDK gera o JSON Schema a partir destes records. */
    record Classification(List<Item> items) {
        record Item(
                @JsonPropertyDescription("id da transação, exatamente como recebido") String id,
                @JsonPropertyDescription("uma das categorias permitidas") String category) {
        }
    }

    /** O que vai para o modelo: nomes curtos economizam tokens em lotes grandes. */
    private record Line(String id, String desc, String loja, String valor, String pluggy) {
    }

    private final ObjectProvider<AnthropicClient> client;
    private final AnthropicProperties properties;
    private final ObjectMapper objectMapper;

    AiClassifier(ObjectProvider<AnthropicClient> client, AnthropicProperties properties, ObjectMapper objectMapper) {
        this.client = client;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    boolean isAvailable() {
        return client.getIfAvailable() != null;
    }

    /** Devolve id -> categoria só com respostas válidas; o que faltar segue para a Pluggy. */
    Map<String, String> classify(List<PendingTransaction> batch) {
        StructuredMessageCreateParams<Classification> params = MessageCreateParams.builder()
                .model(properties.fastModel())
                .maxTokens(MAX_TOKENS)
                .system(SYSTEM_PROMPT)
                // Classificação é simples: pouco raciocínio, resposta mais rápida e barata.
                .outputConfig(StructuredOutputConfig.<Classification>builder()
                        .format(Classification.class)
                        .effort(OutputConfig.Effort.LOW)
                        .build())
                .addUserMessage(toPrompt(batch))
                .build();

        StructuredMessage<Classification> response = client.getObject().messages().create(params);
        if (!response.stopReason().map(StopReason.END_TURN::equals).orElse(false)) {
            throw new IllegalStateException("Resposta incompleta do Claude: " + response.stopReason().orElse(null));
        }

        Set<String> ids = batch.stream().map(PendingTransaction::id).collect(Collectors.toSet());
        Map<String, String> categories = new HashMap<>();
        response.content().stream()
                .flatMap(block -> block.text().stream())
                .flatMap(text -> text.text().items().stream())
                .filter(item -> ids.contains(item.id()) && Categories.isValid(item.category()))
                .forEach(item -> categories.put(item.id(), item.category()));
        return categories;
    }

    private String toPrompt(List<PendingTransaction> batch) {
        return batch.stream()
                .map(tx -> new Line(tx.id(), tx.description(), tx.merchant(), tx.amount().toPlainString(), tx.pluggyCategory()))
                .map(this::toJson)
                .collect(Collectors.joining("\n"));
    }

    private String toJson(Line line) {
        try {
            return objectMapper.writeValueAsString(line);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
