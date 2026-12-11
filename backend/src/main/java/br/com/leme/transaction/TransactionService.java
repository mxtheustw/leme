package br.com.leme.transaction;

import br.com.leme.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class TransactionService {

    /** Chaves muito curtas ("ab") pegariam transações demais. */
    static final int MIN_RULE_KEY_LENGTH = 3;

    private final TransactionRepository transactions;
    private final TransactionReports reports;
    private final RuleRepository rules;

    public TransactionService(TransactionRepository transactions, TransactionReports reports, RuleRepository rules) {
        this.transactions = transactions;
        this.reports = reports;
        this.rules = rules;
    }

    public List<TransactionRow> list(Integer userId, String query, String category, LocalDate from, LocalDate to,
                                     String accountId, int limit) {
        if (category != null && !Categories.isValid(category)) {
            throw new IllegalArgumentException("Categoria desconhecida: " + category);
        }
        if (from != null && to != null && !from.isBefore(to)) {
            throw new IllegalArgumentException("A data inicial precisa ser anterior à final.");
        }
        return reports.list(userId, new TransactionFilter(query, category, from, to, accountId, limit));
    }

    /**
     * Corrige a categoria de uma transação. Com remember, grava uma regra para a descrição
     * e aplica às transações parecidas, exceto as que o usuário já corrigiu à mão.
     */
    @Transactional
    public CategoryChangeResponse setCategory(Integer userId, String transactionId, SetCategoryRequest request) {
        if (!Categories.isValid(request.category())) {
            throw new IllegalArgumentException("Categoria desconhecida: " + request.category());
        }
        Transaction transaction = transactions.findByIdAndUserId(transactionId, userId)
                .orElseThrow(() -> new NotFoundException("Transação não encontrada."));
        transaction.categorize(request.category(), CategorySource.USER);

        int appliedToOthers = 0;
        String key = Categories.descriptionKey(transaction.getDescription());
        if (request.remember() && key.length() >= MIN_RULE_KEY_LENGTH) {
            saveRule(userId, key, request.category());
            appliedToOthers = applyRule(userId, key, request.category(), transactionId);
        }
        // Sem save(): a entidade está gerenciada, e o dirty checking grava as mudanças no commit
        return new CategoryChangeResponse(transactionId, request.category(), appliedToOthers);
    }

    private void saveRule(Integer userId, String key, String category) {
        RuleId id = new RuleId(userId, key);
        rules.findById(id).ifPresentOrElse(
                rule -> rule.setCategory(category),
                () -> rules.save(new Rule(id, category)));
    }

    private int applyRule(Integer userId, String key, String category, String exceptId) {
        List<Transaction> similar = transactions.findNotCategorizedBy(userId, CategorySource.USER).stream()
                .filter(other -> !other.getId().equals(exceptId))
                .filter(other -> key.equals(Categories.descriptionKey(other.getDescription())))
                .toList();
        similar.forEach(other -> other.categorize(category, CategorySource.RULE));
        return similar.size();
    }
}
