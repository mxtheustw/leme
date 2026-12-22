package br.com.leme.user;

/** @param demo true na conta de demonstração: o frontend mostra a faixa e esconde o que não funciona nela. */
public record MeResponse(Integer id, String name, String email, String telegramChatId, boolean demo) {

    static MeResponse from(User user, boolean demo) {
        return new MeResponse(user.getId(), user.getName(), user.getEmail(), user.getTelegramChatId(), demo);
    }
}
