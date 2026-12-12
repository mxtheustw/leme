package br.com.leme.auth;

import org.bouncycastle.crypto.generators.SCrypt;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Confere as senhas criadas pelo frontend antigo: "salt:hash" com scrypt do Node
 * (N=16384, r=8, p=1, 64 bytes; o salt é o texto hexadecimal, usado como está).
 * Só confere: senhas novas usam BCrypt, e as antigas são convertidas no primeiro login.
 */
class LegacyScryptPasswordEncoder implements PasswordEncoder {

    private static final int COST = 16384;
    private static final int BLOCK_SIZE = 8;
    private static final int PARALLELISM = 1;
    private static final int KEY_LENGTH = 64;

    @Override
    public String encode(CharSequence rawPassword) {
        throw new UnsupportedOperationException("O formato scrypt antigo só é usado para conferir senhas.");
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        String[] parts = encodedPassword.split(":");
        if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
            return false;
        }
        byte[] expected;
        try {
            expected = HexFormat.of().parseHex(parts[1]);
        } catch (IllegalArgumentException e) {
            return false;
        }
        byte[] actual = SCrypt.generate(rawPassword.toString().getBytes(StandardCharsets.UTF_8),
                parts[0].getBytes(StandardCharsets.UTF_8), COST, BLOCK_SIZE, PARALLELISM, KEY_LENGTH);
        // Comparação em tempo constante: não revela quantos bytes acertou
        return MessageDigest.isEqual(expected, actual);
    }
}
