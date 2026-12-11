package br.com.leme.pluggy;

public record PluggyItem(String id, String status, Connector connector, String lastUpdatedAt) {

    public record Connector(String name) {
    }
}
