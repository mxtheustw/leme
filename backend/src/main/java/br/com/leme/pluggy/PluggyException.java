package br.com.leme.pluggy;

public class PluggyException extends RuntimeException {

    /** Status HTTP devolvido pela Pluggy, ou 0 quando o erro não veio de uma resposta. */
    private final int status;

    public PluggyException(String message) {
        super(message);
        this.status = 0;
    }

    public PluggyException(String message, int status, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }

    /** 400/404: o pedido estava errado (ex.: item inexistente), não é falha da Pluggy. */
    public boolean isClientError() {
        return status == 400 || status == 404;
    }
}
