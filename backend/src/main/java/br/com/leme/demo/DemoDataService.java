package br.com.leme.demo;

import br.com.leme.insight.InsightService;
import br.com.leme.user.User;
import br.com.leme.user.UserRepository;
import br.com.leme.web.NotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Cria e mantém a conta de demonstração. Os dados são gerados com datas relativas a hoje
 * (seis meses de histórico) e refeitos uma vez por dia, para a demo nunca parecer abandonada.
 */
@Service
public class DemoDataService {

    static final String DEMO_NAME = "Visitante";
    static final String ITEM_NUBANK = "demo-nubank";
    static final String ITEM_INTER = "demo-inter";
    static final String CHECKING = "demo-nubank-conta";
    static final String CARD = "demo-nubank-cartao";
    static final String INTER = "demo-inter-conta";

    /** Chave do advisory lock do Postgres que impede duas gerações ao mesmo tempo. */
    private static final long LOCK_KEY = 7_420_001L;
    private static final int HISTORY_MONTHS = 6;

    private final DemoProperties properties;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final InsightService insights;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public DemoDataService(DemoProperties properties, UserRepository users, PasswordEncoder passwordEncoder,
                           InsightService insights, JdbcTemplate jdbc, Clock clock) {
        this.properties = properties;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.insights = insights;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Garante que a conta de demonstração existe com dados de hoje e a devolve. */
    @Transactional
    public User prepare() {
        if (!properties.enabled()) {
            throw new NotFoundException("A demonstração está desativada.");
        }
        // Dois visitantes entrando juntos: o segundo espera o primeiro terminar (o lock some no fim da transação).
        jdbc.queryForList("select pg_advisory_xact_lock(?)", LOCK_KEY);

        // Senha aleatória e descartada: ninguém entra na demo pelo login normal, só pelo botão.
        User user = users.findByEmail(properties.email())
                .orElseGet(() -> users.save(new User(DEMO_NAME, properties.email(),
                        passwordEncoder.encode(UUID.randomUUID().toString()))));

        LocalDate today = LocalDate.now(clock);
        LocalDate generatedOn = generatedOn(user.getId());
        if (generatedOn == null || generatedOn.isBefore(today)) {
            regenerate(user.getId(), today);
        }
        return user;
    }

    /** Dia em que os dados foram gerados: o last_sync_at das conexões fictícias. */
    private LocalDate generatedOn(Integer userId) {
        Timestamp last = jdbc.queryForObject("select min(last_sync_at) from items where user_id = ?", Timestamp.class, userId);
        return last == null ? null : last.toInstant().atZone(clock.getZone()).toLocalDate();
    }

    private void regenerate(Integer userId, LocalDate today) {
        // Apagar as conexões leva junto contas e transações (ON DELETE CASCADE)
        jdbc.update("delete from items where user_id = ?", userId);
        jdbc.update("delete from alerts where user_id = ?", userId);
        jdbc.update("delete from rules where user_id = ?", userId);

        Timestamp now = Timestamp.from(Instant.now(clock));
        jdbc.update("insert into items (id, user_id, label, last_sync_at) values (?, ?, 'Nubank', ?), (?, ?, 'Inter', ?)",
                ITEM_NUBANK, userId, now, ITEM_INTER, userId, now);
        jdbc.update("""
                insert into accounts (id, item_id, user_id, name, type, subtype, number, balance, credit_limit, available_credit) values
                  (?, ?, ?, 'Nubank Conta', 'BANK', 'CHECKING_ACCOUNT', '0001-9', 4823.57, null, null),
                  (?, ?, ?, 'Nubank Ultravioleta', 'CREDIT', 'CREDIT_CARD', '4321', 2140.90, 5000.00, 2859.10),
                  (?, ?, ?, 'Inter Conta', 'BANK', 'CHECKING_ACCOUNT', '0002-7', 1210.00, null, null)
                """, CHECKING, ITEM_NUBANK, userId, CARD, ITEM_NUBANK, userId, INTER, ITEM_INTER, userId);

        List<Object[]> rows = new DemoTransactions(today, HISTORY_MONTHS).generate().stream()
                .map(t -> new Object[]{t.id(), userId, t.accountId(), t.date(), t.description(), t.amount(), t.merchant(), t.category()})
                .toList();
        jdbc.batchUpdate("""
                insert into transactions (id, user_id, account_id, date, description, amount, merchant, category, category_source, status)
                values (?, ?, ?, ?, ?, ?, ?, ?, 'pluggy', 'POSTED')
                """, rows);

        // Os alertas saem das mesmas regras usadas com dados reais (assinaturas, aumentos, gastos fora do normal)
        insights.refreshAlerts(userId);
    }

    /** Uma transação fictícia. amount com sinal: negativo é saída. */
    record DemoTransaction(String id, String accountId, LocalDate date, String description, BigDecimal amount,
                           String merchant, String category) {
    }

    /**
     * Gera o histórico fictício. A semente do Random é o dia: no mesmo dia os valores são sempre
     * os mesmos (bom para testes), e mudam de um dia para o outro.
     */
    static final class DemoTransactions {

        private record Spend(String description, String merchant, String category, double min, double max, String account) {
        }

        private static final List<Spend> VARIABLE = List.of(
                new Spend("IFOOD *RESTAURANTE", "iFood", "Alimentação", 28, 95, CARD),
                new Spend("PADARIA REAL", "Padaria Real", "Alimentação", 9, 32, CHECKING),
                new Spend("STARBUCKS", "Starbucks", "Alimentação", 18, 42, CARD),
                new Spend("UBER *TRIP", "Uber", "Transporte", 12, 48, CARD),
                new Spend("POSTO SHELL", "Shell", "Transporte", 120, 230, CARD),
                new Spend("PAO DE ACUCAR", "Pão de Açúcar", "Mercado", 60, 290, CARD),
                new Spend("DROGASIL", "Drogasil", "Saúde", 15, 120, CHECKING),
                new Spend("AMAZON MARKETPLACE", "Amazon", "Compras", 40, 260, CARD),
                new Spend("CINEMARK", "Cinemark", "Lazer", 40, 110, CARD),
                new Spend("PETZ", "Petz", "Pets", 50, 180, CARD));

        private final LocalDate today;
        private final LocalDate start;
        private final Random random;
        private final List<DemoTransaction> out = new ArrayList<>();

        DemoTransactions(LocalDate today, int months) {
            this.today = today;
            this.start = today.withDayOfMonth(1).minusMonths(months - 1L);
            this.random = new Random(today.toEpochDay());
        }

        List<DemoTransaction> generate() {
            // Mês da cobrança mais recente da Netflix (dia 9): é nela que o preço sobe, gerando o alerta de aumento
            LocalDate lastNetflix = today.getDayOfMonth() >= 9 ? today.withDayOfMonth(1) : today.withDayOfMonth(1).minusMonths(1);
            for (LocalDate month = start; !month.isAfter(today); month = month.plusMonths(1)) {
                boolean raised = !month.isBefore(lastNetflix);
                monthly(month, 5, "SALARIO ACME LTDA", "Acme", "Salário", 6800.00, INTER);
                monthly(month, 6, "TRANSF ENTRE CONTAS", null, "Transferências", -3000.00, INTER);
                monthly(month, 6, "TRANSF ENTRE CONTAS", null, "Transferências", 3000.00, CHECKING);
                monthly(month, 5, "ALUGUEL APTO", null, "Moradia", -1900.00, CHECKING);
                monthly(month, 7, "APLICACAO CDB", null, "Investimentos", -500.00, CHECKING);
                monthly(month, 10, "ENEL ENERGIA", "Enel", "Contas e serviços", -between(165, 215), CHECKING);
                monthly(month, 12, "VIVO FIBRA", "Vivo", "Contas e serviços", -119.99, CHECKING);
                monthly(month, 9, "NETFLIX.COM", "Netflix", "Assinaturas", raised ? -55.90 : -44.90, CARD);
                monthly(month, 11, "SPOTIFY", "Spotify", "Assinaturas", -21.90, CARD);
                monthly(month, 15, "SMARTFIT", "Smart Fit", "Saúde", -119.90, CARD);
                monthly(month, 20, "PAGAMENTO FATURA NUBANK", null, "Pagamento de fatura", -between(1900, 2600), CHECKING);
            }
            for (LocalDate day = start; !day.isAfter(today); day = day.plusDays(1)) {
                int count = random.nextInt(4); // 0 a 3 compras por dia
                for (int i = 0; i < count; i++) {
                    Spend spend = VARIABLE.get(random.nextInt(VARIABLE.size()));
                    add(day, spend.description(), spend.merchant(), spend.category(), -between(spend.min(), spend.max()), spend.account());
                }
            }
            // Assinatura que começou há pouco (duas cobranças): gera o alerta de "nova cobrança recorrente"
            add(today.minusDays(33), "DISNEY PLUS", "Disney+", "Assinaturas", -33.90, CARD);
            add(today.minusDays(3), "DISNEY PLUS", "Disney+", "Assinaturas", -33.90, CARD);
            // Compra bem acima do típico da categoria: gera o alerta de gasto fora do padrão
            add(today.minusDays(2), "FAST SHOP *SMART TV", "Fast Shop", "Compras", -1899.00, CARD);
            add(today.minusDays(3), "PIX RECEBIDO JOAO P", null, "Outras receitas", 250.00, CHECKING);
            return out;
        }

        private void monthly(LocalDate month, int day, String description, String merchant, String category,
                             double amount, String account) {
            LocalDate date = month.withDayOfMonth(Math.min(day, month.lengthOfMonth()));
            if (!date.isAfter(today)) {
                add(date, description, merchant, category, amount, account);
            }
        }

        private void add(LocalDate date, String description, String merchant, String category, double amount, String account) {
            String id = "demo-%s-%03d".formatted(date, out.size());
            out.add(new DemoTransaction(id, account, date, description,
                    BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP), merchant, category));
        }

        private double between(double min, double max) {
            return min + random.nextDouble() * (max - min);
        }
    }
}
