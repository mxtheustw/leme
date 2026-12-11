package br.com.leme.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class AnthropicConfig {

    /**
     * O cliente só existe quando há chave. Quem usa recebe ObjectProvider e decide o que fazer
     * sem ele, então o app sobe e funciona (sem IA) num ambiente sem a chave.
     * O cliente é AutoCloseable: o Spring chama close() ao desligar e libera as conexões HTTP.
     */
    @Bean
    @ConditionalOnExpression("!'${leme.anthropic.api-key:}'.isBlank()")
    AnthropicClient anthropicClient(AnthropicProperties properties) {
        return AnthropicOkHttpClient.builder()
                .apiKey(properties.apiKey())
                .baseUrl(properties.baseUrl())
                .build();
    }
}
