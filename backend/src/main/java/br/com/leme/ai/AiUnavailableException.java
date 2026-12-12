package br.com.leme.ai;

/** O recurso precisa da IA e a chave da Anthropic não está configurada. */
public class AiUnavailableException extends RuntimeException {

    public AiUnavailableException(String message) {
        super(message);
    }
}
