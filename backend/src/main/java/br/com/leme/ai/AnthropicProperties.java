package br.com.leme.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuração da API da Anthropic (prefixo leme.anthropic no application.yml). */
@ConfigurationProperties(prefix = "leme.anthropic")
public record AnthropicProperties(String apiKey, String baseUrl, String model, String fastModel) {
}
