package br.com.leme.user;

import br.com.leme.demo.DemoProperties;
import com.anthropic.client.AnthropicClient;
import org.springframework.beans.factory.ObjectProvider;
import br.com.leme.demo.DemoRestrictedException;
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
    private final DemoProperties demo;
    private final ObjectProvider<AnthropicClient> anthropic;

    // ObjectProvider: o cliente da Anthropic só existe quando há chave (ver AnthropicConfig)
    public UserService(UserRepository users, PasswordEncoder passwordEncoder, DemoProperties demo,
                       ObjectProvider<AnthropicClient> anthropic) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.demo = demo;
        this.anthropic = anthropic;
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
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public MeResponse me(Integer userId) {
        return toResponse(find(userId));
    }

    @Transactional
    public MeResponse changeTelegram(Integer userId, TelegramRequest request) {
        User user = find(userId);
        if (isDemo(user)) {
            throw new DemoRestrictedException("Na demonstração não dá para configurar o Telegram: os dados são fictícios.");
        }
        String chatId = request.chatId() == null || request.chatId().isBlank() ? null : request.chatId();
        user.changeTelegramChatId(chatId);
        return toResponse(user);
    }

    private boolean isDemo(User user) {
        return user.getEmail().equals(demo.email());
    }

    private MeResponse toResponse(User user) {
        return MeResponse.from(user, isDemo(user), anthropic.getIfAvailable() != null);
    }

    private User find(Integer userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
    }
}
