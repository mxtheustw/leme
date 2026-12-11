package br.com.leme.web;

public class UnauthenticatedException extends RuntimeException {

    public UnauthenticatedException() {
        super("Faça login para continuar.");
    }
}
