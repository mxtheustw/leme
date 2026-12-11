package br.com.leme.insight;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

/** Tipos de alerta gerados pelos insights. Gravados no banco com o valor em português. */
public enum AlertKind {
    SUBSCRIPTION("assinatura"),
    PRICE_INCREASE("aumento"),
    HIGH_SPENDING("gasto_alto"),
    DUPLICATE("duplicada"),
    CATEGORY("categoria");

    private final String dbValue;

    AlertKind(String dbValue) {
        this.dbValue = dbValue;
    }

    @JsonValue
    public String dbValue() {
        return dbValue;
    }

    public static AlertKind fromDbValue(String value) {
        return Arrays.stream(values())
                .filter(kind -> kind.dbValue.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Tipo de alerta desconhecido: " + value));
    }
}
