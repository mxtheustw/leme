package br.com.leme.user;

import br.com.leme.web.NotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {

    static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    /** Cria o usuário, ou atualiza nome e senha se o e-mail já existir. */
    @Transactional
    public MeResponse createOrUpdate(String name, String email, String password) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Informe o nome.");
        }
        if (email == null || !email.contains("@")) {
            throw new IllegalArgumentException("Informe um e-mail válido.");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Use uma senha com pelo menos %d caracteres.".formatted(MIN_PASSWORD_LENGTH));
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String hash = passwordEncoder.encode(password);
        User user = users.findByEmail(normalizedEmail)
                .map(existing -> {
                    existing.rename(name.trim());
                    existing.changePasswordHash(hash);
                    return existing;
                })
                .orElseGet(() -> users.save(new User(name.trim(), normalizedEmail, hash)));
        return MeResponse.from(user);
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
