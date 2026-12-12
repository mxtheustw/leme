package br.com.leme.auth;

import br.com.leme.user.MeResponse;
import br.com.leme.user.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

/** Login em JSON. O logout é tratado pelo próprio Spring Security (POST /api/auth/logout). */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final UserService userService;

    AuthController(AuthenticationManager authenticationManager, SecurityContextRepository securityContextRepository,
                   UserService userService) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.userService = userService;
    }

    /** Senha errada ou e-mail inexistente: BadCredentialsException, tratada como 401 com a mesma mensagem. */
    @PostMapping("/login")
    MeResponse login(@Valid @RequestBody LoginRequest login, HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                login.email().trim().toLowerCase(Locale.ROOT), login.password()));

        // Session fixation: troca o id da sessão no login, para um id anterior (talvez plantado) não valer mais
        request.getSession(true);
        request.changeSessionId();

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        AuthenticatedUser user = (AuthenticatedUser) authentication.getPrincipal();
        return userService.me(user.getId());
    }

    /** Entrega o token CSRF (também vai no cookie XSRF-TOKEN). O frontend o devolve no header X-XSRF-TOKEN. */
    @GetMapping("/csrf")
    CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }
}
