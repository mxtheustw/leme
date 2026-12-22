package br.com.leme.demo;

/** Ação que a conta de demonstração não pode fazer (vira 403). */
public class DemoRestrictedException extends RuntimeException {

    public DemoRestrictedException(String message) {
        super(message);
    }
}
