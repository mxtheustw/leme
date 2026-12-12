package br.com.leme.insight;

/** Alerta calculado, ainda não gravado. key evita gravar o mesmo alerta duas vezes. */
public record AlertDraft(String key, AlertKind kind, String title, String body) {
}
