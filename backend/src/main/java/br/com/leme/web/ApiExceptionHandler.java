package br.com.leme.web;

import br.com.leme.ai.AiUnavailableException;
import br.com.leme.demo.DemoLimitException;
import br.com.leme.demo.DemoRestrictedException;
import br.com.leme.pluggy.PluggyException;
import com.anthropic.errors.AnthropicException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converte exceções em respostas JSON no formato Problem Details (RFC 9457):
 * {"status": 404, "title": "Não encontrado", "detail": "..."}.
 */
@RestControllerAdvice
class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Não encontrado", e.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException e) {
        return problem(HttpStatus.CONFLICT, "Conflito", e.getMessage());
    }

    @ExceptionHandler(DemoRestrictedException.class)
    ProblemDetail demoRestricted(DemoRestrictedException e) {
        return problem(HttpStatus.FORBIDDEN, "Indisponível na demonstração", e.getMessage());
    }

    @ExceptionHandler(DemoLimitException.class)
    ProblemDetail demoLimit(DemoLimitException e) {
        return problem(HttpStatus.TOO_MANY_REQUESTS, "Limite da demonstração", e.getMessage());
    }

    @ExceptionHandler(UnauthenticatedException.class)
    ProblemDetail unauthenticated(UnauthenticatedException e) {
        return problem(HttpStatus.UNAUTHORIZED, "Não autenticado", e.getMessage());
    }

    /** Mesma mensagem para e-mail inexistente e senha errada: não revela quais e-mails têm conta. */
    @ExceptionHandler(BadCredentialsException.class)
    ProblemDetail badCredentials(BadCredentialsException e) {
        return problem(HttpStatus.UNAUTHORIZED, "Não autenticado", "E-mail ou senha incorretos.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badRequest(IllegalArgumentException e) {
        return problem(HttpStatus.BAD_REQUEST, "Requisição inválida", e.getMessage());
    }

    /** Corpo da requisição com @Valid que não passou na validação. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalidBody(MethodArgumentNotValidException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Dados inválidos", "Confira os campos destacados.");
        problem.setProperty("errors", errors);
        return problem;
    }

    /** Parâmetros de URL (@RequestParam, @PathVariable) com anotações de validação. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    ProblemDetail invalidParameters(HandlerMethodValidationException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        e.getParameterValidationResults().forEach(result -> errors.putIfAbsent(
                result.getMethodParameter().getParameterName(),
                result.getResolvableErrors().getFirst().getDefaultMessage()));
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Dados inválidos", "Confira os parâmetros da requisição.");
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail typeMismatch(MethodArgumentTypeMismatchException e) {
        return problem(HttpStatus.BAD_REQUEST, "Requisição inválida", "Valor inválido para '%s'.".formatted(e.getName()));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ProblemDetail missingParameter(MissingServletRequestParameterException e) {
        return problem(HttpStatus.BAD_REQUEST, "Requisição inválida", "Parâmetro obrigatório: '%s'.".formatted(e.getParameterName()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail unreadableBody(HttpMessageNotReadableException e) {
        return problem(HttpStatus.BAD_REQUEST, "Requisição inválida", "O corpo da requisição não é um JSON válido.");
    }

    /** Falha na Pluggy: o problema está num serviço externo, não no nosso servidor. */
    @ExceptionHandler(PluggyException.class)
    ProblemDetail pluggy(PluggyException e) {
        log.warn("Erro na Pluggy: {}", e.getMessage());
        return problem(HttpStatus.BAD_GATEWAY, "Falha na Pluggy", "Não foi possível falar com a Pluggy. Tente de novo em instantes.");
    }

    @ExceptionHandler(AiUnavailableException.class)
    ProblemDetail aiUnavailable(AiUnavailableException e) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "IA indisponível", e.getMessage());
    }

    /** Erro da API da Anthropic (limite de uso, sobrecarga, rede): também é serviço externo. */
    @ExceptionHandler(AnthropicException.class)
    ProblemDetail anthropic(AnthropicException e) {
        log.warn("Erro na API da Anthropic: {}", e.getMessage());
        return problem(HttpStatus.BAD_GATEWAY, "Falha na IA", "O assistente não respondeu agora. Tente de novo em instantes.");
    }

    /** Qualquer outro erro: registra o detalhe no log e não expõe nada interno ao cliente. */
    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception e) {
        log.error("Erro inesperado", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Algo deu errado. Tente de novo em instantes.");
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
