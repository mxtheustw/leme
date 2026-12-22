package br.com.leme.demo;

import br.com.leme.user.UserRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * A "trava" da conta de demonstração. Os services chamam estes métodos antes de ações que
 * falam com a Pluggy, mexem em configurações ou gastam crédito da Anthropic.
 */
@Component
public class DemoGuard {

    private final DemoProperties properties;
    private final UserRepository users;
    private final Clock clock;

    // Contador de perguntas do dia. Fica em memória: se a API reiniciar, recomeça do zero (aceitável para uma demo).
    private LocalDate chatDay;
    private int chatCount;

    public DemoGuard(DemoProperties properties, UserRepository users, Clock clock) {
        this.properties = properties;
        this.users = users;
        this.clock = clock;
    }

    /** É a conta de demonstração? Vale mesmo com a demo desligada, para sessões antigas continuarem travadas. */
    public boolean isDemo(Integer userId) {
        return userId != null && users.existsByIdAndEmail(userId, properties.email());
    }

    /** Barra a ação na conta de demonstração. {@code action} completa a frase "Na demonstração não dá para ...". */
    public void requireRealAccount(Integer userId, String action) {
        if (isDemo(userId)) {
            throw new DemoRestrictedException("Na demonstração não dá para %s: os dados são fictícios.".formatted(action));
        }
    }

    /**
     * Conta uma pergunta ao assistente feita pela demonstração. synchronized: duas requisições
     * ao mesmo tempo não podem ler e incrementar o contador juntas (race condition).
     */
    public synchronized void useChatQuota(Integer userId) {
        if (!isDemo(userId)) {
            return;
        }
        LocalDate today = LocalDate.now(clock);
        if (!today.equals(chatDay)) {
            chatDay = today;
            chatCount = 0;
        }
        if (chatCount >= properties.chatDailyLimit()) {
            throw new DemoLimitException("A demonstração atingiu o limite de perguntas de hoje. Volte amanhã!");
        }
        chatCount++;
    }
}
