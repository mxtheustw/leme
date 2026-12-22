package br.com.leme.demo;

import br.com.leme.MutableClock;
import br.com.leme.config.TimeConfig;
import br.com.leme.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DemoGuardTest {

    static final String DEMO_EMAIL = "demo@leme.app";
    static final int DEMO_ID = 7;
    static final int REAL_ID = 1;

    MutableClock clock = new MutableClock(Instant.parse("2026-12-15T15:00:00Z"), TimeConfig.ZONE);
    UserRepository users = mock(UserRepository.class);
    DemoGuard guard = new DemoGuard(new DemoProperties(true, DEMO_EMAIL, 2), users, clock);

    @BeforeEach
    void setUp() {
        when(users.existsByIdAndEmail(DEMO_ID, DEMO_EMAIL)).thenReturn(true);
    }

    @Test
    void blocksOnlyTheDemoAccount() {
        assertThatThrownBy(() -> guard.requireRealAccount(DEMO_ID, "sincronizar com os bancos"))
                .isInstanceOf(DemoRestrictedException.class)
                .hasMessage("Na demonstração não dá para sincronizar com os bancos: os dados são fictícios.");
        assertThatCode(() -> guard.requireRealAccount(REAL_ID, "sincronizar com os bancos")).doesNotThrowAnyException();
    }

    @Test
    void limitsDemoQuestionsPerDayAndResetsTheNextDay() {
        guard.useChatQuota(DEMO_ID);
        guard.useChatQuota(DEMO_ID);
        assertThatThrownBy(() -> guard.useChatQuota(DEMO_ID)).isInstanceOf(DemoLimitException.class);

        clock.advance(Duration.ofDays(1));
        assertThatCode(() -> guard.useChatQuota(DEMO_ID)).doesNotThrowAnyException();
    }

    @Test
    void realAccountsHaveNoChatLimit() {
        for (int i = 0; i < 10; i++) {
            guard.useChatQuota(REAL_ID);
        }
    }
}
