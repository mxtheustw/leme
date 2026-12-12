package br.com.leme.insight;

import br.com.leme.transaction.TransactionRepository;
import br.com.leme.transaction.TransactionSnapshot;
import br.com.leme.user.User;
import br.com.leme.user.UserRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Liga a lógica pura (detector e regras de alerta) ao banco de dados. */
@Service
public class InsightService {

    /** Histórico usado nos cálculos: um pouco mais de 1 ano. */
    static final int HISTORY_DAYS = 400;

    private final TransactionRepository transactions;
    private final AlertRepository alerts;
    private final UserRepository users;
    private final SubscriptionDetector subscriptionDetector;
    private final AlertBuilder alertBuilder;
    private final Clock clock;

    public InsightService(TransactionRepository transactions, AlertRepository alerts, UserRepository users,
                          SubscriptionDetector subscriptionDetector, AlertBuilder alertBuilder, Clock clock) {
        this.transactions = transactions;
        this.alerts = alerts;
        this.users = users;
        this.subscriptionDetector = subscriptionDetector;
        this.alertBuilder = alertBuilder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Subscription> subscriptions(Integer userId) {
        LocalDate today = LocalDate.now(clock);
        return subscriptionDetector.detect(history(userId, today), today);
    }

    /** Recalcula os alertas e grava só os que ainda não existem. Devolve os novos. */
    @Transactional
    public List<Alert> refreshAlerts(Integer userId) {
        LocalDate today = LocalDate.now(clock);
        List<TransactionSnapshot> history = history(userId, today);
        List<AlertDraft> drafts = alertBuilder.build(history, subscriptionDetector.detect(history, today), today);

        Set<String> existingKeys = alerts.findKeysByUserId(userId);
        // getReferenceById não vai ao banco: cria um proxy só com o id, suficiente para a chave estrangeira
        User user = users.getReferenceById(userId);
        List<Alert> created = drafts.stream()
                .filter(draft -> existingKeys.add(draft.key()))
                .map(draft -> new Alert(user, draft.key(), draft.kind(), draft.title(), draft.body()))
                .toList();
        return alerts.saveAll(created);
    }

    @Transactional(readOnly = true)
    public List<Alert> latestAlerts(Integer userId, int limit) {
        return alerts.findByUserIdOrderByCreatedAtDescIdDesc(userId, Limit.of(limit));
    }

    @Transactional(readOnly = true)
    public long unreadAlerts(Integer userId) {
        return alerts.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markAllAlertsRead(Integer userId) {
        alerts.markAllRead(userId);
    }

    private List<TransactionSnapshot> history(Integer userId, LocalDate today) {
        return transactions.findSnapshots(userId, today.minusDays(HISTORY_DAYS));
    }
}
