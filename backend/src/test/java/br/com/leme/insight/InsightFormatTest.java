package br.com.leme.insight;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class InsightFormatTest {

    @Test
    void formatsMoneyInBrazilianReais() {
        assertThat(InsightFormat.money(new BigDecimal("1234.5"))).isEqualTo("R$ 1.234,50");
        assertThat(InsightFormat.money(new BigDecimal("55.9"))).isEqualTo("R$ 55,90");
    }

    @Test
    void formatsDate() {
        assertThat(InsightFormat.date(LocalDate.of(2026, 3, 5))).isEqualTo("05/03/2026");
    }

    @Test
    void prettifiesDescriptions() {
        assertThat(InsightFormat.pretty("NETFLIX.COM 123456")).isEqualTo("Netflix.com");
        assertThat(InsightFormat.pretty("  SPOTIFY   BRASIL ")).isEqualTo("Spotify Brasil");
        assertThat(InsightFormat.pretty("UBER 12")).isEqualTo("Uber 12");
    }
}
