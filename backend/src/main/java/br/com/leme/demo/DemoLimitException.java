package br.com.leme.demo;

/** A demonstração atingiu o limite diário de perguntas ao assistente (vira 429). */
public class DemoLimitException extends RuntimeException {

    public DemoLimitException(String message) {
        super(message);
    }
}
