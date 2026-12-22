package br.com.leme.user;

/**
 * @param demo      true na conta de demonstração: o frontend mostra a faixa e esconde o que não funciona nela.
 * @param assistant true quando a IA está configurada (há chave da Anthropic): sem ela, o frontend esconde o assistente.
 */
public record MeResponse(Integer id, String name, String email, String telegramChatId, boolean demo, boolean assistant) {

    static MeResponse from(User user, boolean demo, boolean assistant) {
        return new MeResponse(user.getId(), user.getName(), user.getEmail(), user.getTelegramChatId(), demo, assistant);
    }
}
