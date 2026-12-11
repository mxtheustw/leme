package br.com.leme.pluggy;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "leme.pluggy")
public record PluggyProperties(String baseUrl, String clientId, String clientSecret) {
}
