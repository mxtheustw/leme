package br.com.leme.transaction;

import java.text.Normalizer;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Categorias fixas do app e a chave que identifica um estabelecimento. */
public final class Categories {

    public static final List<String> ALL = List.of(
            "Alimentação", "Mercado", "Transporte", "Moradia", "Contas e serviços", "Assinaturas", "Saúde",
            "Educação", "Lazer", "Compras", "Viagem", "Cuidados pessoais", "Pets", "Impostos e taxas",
            "Salário", "Outras receitas", "Investimentos", "Transferências", "Pagamento de fatura", "Outros");

    public static final String OTHERS = "Outros";

    /** Não contam como gasto nem como receita: o dinheiro só mudou de lugar. */
    public static final Set<String> NEUTRAL = Set.of("Investimentos", "Transferências", "Pagamento de fatura");
    public static final Set<String> INCOME = Set.of("Salário", "Outras receitas");

    private static final Pattern ACCENTS = Pattern.compile("\\p{M}");
    private static final Pattern NOISE_WORDS =
            Pattern.compile("\\b(parc(ela)?|pag(to|amento)?|compra|debito|credito|pix|ted|doc|cartao)\\b");
    private static final Pattern DATES = Pattern.compile("\\d{1,2}/\\d{1,2}(/\\d{2,4})?");
    private static final Pattern DIGITS = Pattern.compile("[0-9]+");
    private static final Pattern NON_LETTERS = Pattern.compile("[^a-z ]+");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final int MAX_KEY_LENGTH = 40;

    private Categories() {
    }

    public static boolean isValid(String category) {
        return category != null && ALL.contains(category);
    }

    /** Neutra ou receita: não entra nas contas de gasto. */
    public static boolean isNeutralOrIncome(String category) {
        return category != null && (NEUTRAL.contains(category) || INCOME.contains(category));
    }

    /**
     * Normaliza a descrição do banco para identificar o estabelecimento:
     * "Compra Cartão NETFLIX.COM 12/03" vira "netflix com".
     * Usada para lembrar categorias e para achar assinaturas.
     */
    public static String descriptionKey(String description) {
        String key = Normalizer.normalize(description.toLowerCase(), Normalizer.Form.NFD);
        key = ACCENTS.matcher(key).replaceAll("");
        key = NOISE_WORDS.matcher(key).replaceAll(" ");
        key = DATES.matcher(key).replaceAll(" ");
        key = DIGITS.matcher(key).replaceAll(" ");
        key = NON_LETTERS.matcher(key).replaceAll(" ");
        key = SPACES.matcher(key).replaceAll(" ").trim();
        return key.length() > MAX_KEY_LENGTH ? key.substring(0, MAX_KEY_LENGTH) : key;
    }
}
