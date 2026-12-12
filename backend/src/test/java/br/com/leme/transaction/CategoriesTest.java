package br.com.leme.transaction;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class CategoriesTest {

    @ParameterizedTest(name = "\"{0}\" vira \"{1}\"")
    @CsvSource({
            "'NETFLIX.COM', 'netflix com'",
            "'Netflix.com 123456', 'netflix com'",
            "'Compra Cartão Padaria São João', 'padaria sao joao'",
            "'PIX ENVIADO - MARIA', 'enviado maria'",
            "'LOJA X PARC 03/10', 'loja x'",
            "'Pagamento Débito Uber *Trip 12/03/2026', 'uber trip'",
            "'   ', ''",
    })
    void normalizesDescriptions(String description, String expected) {
        assertThat(Categories.descriptionKey(description)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"Transferências, true", "Investimentos, true", "Pagamento de fatura, true", "Salário, true",
            "Outras receitas, true", "Alimentação, false", "Outros, false"})
    void identifiesNeutralAndIncomeCategories(String category, boolean expected) {
        assertThat(Categories.isNeutralOrIncome(category)).isEqualTo(expected);
    }

    @org.junit.jupiter.api.Test
    void limitsKeyTo40Characters() {
        assertThat(Categories.descriptionKey("a".repeat(60))).hasSize(40);
    }
}
