package br.com.leme.user;

import br.com.leme.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;

    public UserService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public MeResponse me(Integer userId) {
        return MeResponse.from(find(userId));
    }

    @Transactional
    public MeResponse changeTelegram(Integer userId, TelegramRequest request) {
        User user = find(userId);
        String chatId = request.chatId() == null || request.chatId().isBlank() ? null : request.chatId();
        user.changeTelegramChatId(chatId);
        return MeResponse.from(user);
    }

    private User find(Integer userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
    }
}
