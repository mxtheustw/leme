package br.com.leme.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Modo demonstração (prefixo leme.demo no application.yml): uma conta com dados fictícios
 * que qualquer pessoa pode abrir pela tela de login, sem senha.
 *
 * @param enabled        liga o botão "Entrar como demonstração" (POST /api/auth/demo)
 * @param email          e-mail da conta de demonstração, usado para reconhecê-la
 * @param chatDailyLimit perguntas ao assistente por dia, somando todos os visitantes (cada uma custa crédito da Anthropic)
 */
@ConfigurationProperties(prefix = "leme.demo")
public record DemoProperties(boolean enabled, String email, int chatDailyLimit) {
}
