package br.com.leme.sync;

import java.util.List;

public record SyncReport(int items, int accounts, int transactions, List<String> errors) {
}
