package br.com.leme.chat;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** O histórico vem do cliente a cada pergunta: o servidor não guarda conversas. */
public record ChatRequest(@NotNull(message = "Envie as mensagens da conversa.") List<ChatMessage> messages) {
}
