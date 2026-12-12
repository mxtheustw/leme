package br.com.leme.chat;

/** Uma mensagem do histórico, como o frontend envia. role é "user" ou "assistant". */
public record ChatMessage(String role, String content) {
}
