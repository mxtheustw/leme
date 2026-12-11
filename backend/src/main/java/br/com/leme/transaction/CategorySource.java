package br.com.leme.transaction;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

/** De onde veio a categoria de uma transação. Gravado no banco em minúsculas. */
public enum CategorySource {
    USER("user"),
    RULE("rule"),
    AI("ai"),
    PLUGGY("pluggy");

    private final String dbValue;

    CategorySource(String dbValue) {
        this.dbValue = dbValue;
    }

    @JsonValue
    public String dbValue() {
        return dbValue;
    }

    public static CategorySource fromDbValue(String value) {
        return Arrays.stream(values())
                .filter(source -> source.dbValue.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Origem de categoria desconhecida: " + value));
    }
}
