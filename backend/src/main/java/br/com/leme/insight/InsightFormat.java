package br.com.leme.insight;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;

/** Formatação dos textos dos alertas. */
final class InsightFormat {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATE_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Pattern LONG_NUMBERS = Pattern.compile("\\b\\d{3,}\\b");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern WORD_START = Pattern.compile("(^|\\s)\\S");

    private InsightFormat() {
    }

    /** R$ 1.234,56 (com espaço normal; o Java usa espaço não separável). */
    static String money(BigDecimal value) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(value).replace(' ', ' ');
    }

    static String date(LocalDate date) {
        return DATE_BR.format(date);
    }

    /** "NETFLIX.COM 123456" vira "Netflix.com". */
    static String pretty(String description) {
        String text = LONG_NUMBERS.matcher(description).replaceAll(" ");
        text = SPACES.matcher(text).replaceAll(" ").trim().toLowerCase(PT_BR);
        return WORD_START.matcher(text).replaceAll(match -> match.group().toUpperCase(PT_BR));
    }
}
