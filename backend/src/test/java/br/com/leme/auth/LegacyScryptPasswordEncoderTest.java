package br.com.leme.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LegacyScryptPasswordEncoderTest {

    /** Gerado com o mesmo código do frontend (scripts/create-user.mjs) para a senha "senha-forte-123". */
    static final String NODE_HASH = "0123456789abcdef0123456789abcdef:bc71d63011ae1c0557b085a827c4e7e209835ed74aa14358a2d5b837c8a2b6aeb77136e1cca2279fa87e29eeb145ae75fea0ac0bf122f0631cff8d87a9a03e01";

    final LegacyScryptPasswordEncoder encoder = new LegacyScryptPasswordEncoder();

    @Test
    void acceptsPasswordsCreatedByTheFrontend() {
        assertThat(encoder.matches("senha-forte-123", NODE_HASH)).isTrue();
    }

    @Test
    void rejectsWrongPasswords() {
        assertThat(encoder.matches("senha-forte-124", NODE_HASH)).isFalse();
        assertThat(encoder.matches("", NODE_HASH)).isFalse();
    }

    @Test
    void rejectsMalformedHashes() {
        assertThat(encoder.matches("senha-forte-123", "sem-dois-pontos")).isFalse();
        assertThat(encoder.matches("senha-forte-123", "salt:nao-e-hex")).isFalse();
        assertThat(encoder.matches("senha-forte-123", ":")).isFalse();
        assertThat(encoder.matches("senha-forte-123", null)).isFalse();
    }

    @Test
    void neverCreatesNewHashes() {
        assertThatThrownBy(() -> encoder.encode("x")).isInstanceOf(UnsupportedOperationException.class);
    }
}
