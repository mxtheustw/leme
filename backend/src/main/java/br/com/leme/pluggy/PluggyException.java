package br.com.leme.pluggy;

public class PluggyException extends RuntimeException {

    public PluggyException(String message) {
        super(message);
    }

    public PluggyException(String message, Throwable cause) {
        super(message, cause);
    }
}
