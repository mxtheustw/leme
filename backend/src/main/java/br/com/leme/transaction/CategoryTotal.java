package br.com.leme.transaction;

import java.math.BigDecimal;

public record CategoryTotal(String category, BigDecimal total, int count) {
}
