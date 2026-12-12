package br.com.leme.transaction;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PluggyCategoryMappingTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "Credit card payment, Pagamento de fatura",
            "Fixed income, Investimentos",
            "Transfer - PIX, Transferências",
            "Salary, Salário",
            "Cashback, Outras receitas",
            "Groceries, Mercado",
            "Food delivery, Alimentação",
            "Gas stations, Transporte",
            "Rent, Moradia",
            "Telecommunications, Contas e serviços",
            "Video streaming, Assinaturas",
            "Pharmacy, Saúde",
            "Bookstore, Educação",
            "Gym, Lazer",
            "Airport and airlines, Viagem",
            "Pet supplies and vet, Pets",
            "Beauty, Cuidados pessoais",
            "Bank fees, Impostos e taxas",
            "Clothing, Compras",
    })
    void mapsPluggyCategories(String pluggy, String expected) {
        assertThat(Categories.fromPluggy(pluggy, new BigDecimal("-10"))).isEqualTo(expected);
    }

    @Test
    void firstMatchWinsAndIgnoresCase() {
        // "online shopping" casa com Compras, mas "streaming" vem antes na lista
        assertThat(Categories.fromPluggy("ONLINE STREAMING SHOPPING", new BigDecimal("-10"))).isEqualTo("Assinaturas");
    }

    @Test
    void unknownCategoryFallsBackBySign() {
        assertThat(Categories.fromPluggy("Something new", new BigDecimal("25"))).isEqualTo("Outras receitas");
        assertThat(Categories.fromPluggy(null, new BigDecimal("-25"))).isEqualTo("Outros");
    }
}
