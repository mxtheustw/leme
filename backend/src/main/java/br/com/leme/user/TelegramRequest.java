package br.com.leme.user;

import jakarta.validation.constraints.Pattern;

/** chatId vazio ou nulo desliga os avisos. */
public record TelegramRequest(
        @Pattern(regexp = "^(-?\\d{1,20})?$", message = "O chat ID do Telegram é um número.") String chatId
) {
}
