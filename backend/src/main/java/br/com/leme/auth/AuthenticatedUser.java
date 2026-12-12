package br.com.leme.auth;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * O usuário logado, como o Spring Security o enxerga. Fica guardado na sessão (por isso é Serializable,
 * via UserDetails). O hash da senha é apagado depois do login (CredentialsContainer).
 */
public final class AuthenticatedUser implements UserDetails, CredentialsContainer {

    private final Integer id;
    private final String name;
    private final String email;
    private String passwordHash;

    public AuthenticatedUser(Integer id, String name, String email, String passwordHash) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public void eraseCredentials() {
        this.passwordHash = null;
    }
}
