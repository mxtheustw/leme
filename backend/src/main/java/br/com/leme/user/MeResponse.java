package br.com.leme.user;

public record MeResponse(Integer id, String name, String email, String telegramChatId) {

    static MeResponse from(User user) {
        return new MeResponse(user.getId(), user.getName(), user.getEmail(), user.getTelegramChatId());
    }
}
