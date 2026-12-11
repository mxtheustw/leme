package br.com.leme.auth;

import br.com.leme.user.User;
import br.com.leme.user.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Ponte entre o Spring Security e a tabela users.
 * UserDetailsPasswordService: quando a senha está num formato antigo, o Spring Security
 * chama updatePassword logo após um login certo, já com o hash novo (BCrypt).
 */
@Service
class LemeUserDetailsService implements UserDetailsService, UserDetailsPasswordService {

    private final UserRepository users;

    LemeUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        return users.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .map(LemeUserDetailsService::toAuthenticatedUser)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
    }

    @Override
    @Transactional
    public UserDetails updatePassword(UserDetails user, String newPasswordHash) {
        User entity = users.findByEmail(user.getUsername()).orElseThrow();
        entity.changePasswordHash(newPasswordHash);
        return toAuthenticatedUser(entity);
    }

    private static AuthenticatedUser toAuthenticatedUser(User user) {
        return new AuthenticatedUser(user.getId(), user.getName(), user.getEmail(), user.getPasswordHash());
    }
}
