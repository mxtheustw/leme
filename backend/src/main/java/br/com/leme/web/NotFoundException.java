package br.com.leme.web;

/** Recurso inexistente ou de outro usuário (para quem pergunta, os dois casos são iguais). */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
