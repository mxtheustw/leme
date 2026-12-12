package br.com.leme.categorization;

import br.com.leme.transaction.CategorySource;

record CategoryAssignment(String transactionId, String category, CategorySource source) {
}
