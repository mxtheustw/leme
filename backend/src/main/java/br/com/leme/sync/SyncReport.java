package br.com.leme.sync;

import java.util.List;

public record SyncReport(int items, int accounts, int transactions, int categorized, int newAlerts, List<String> errors) {
}
