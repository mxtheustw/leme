package br.com.leme.categorization;

import br.com.leme.transaction.Categories;
import br.com.leme.transaction.CategorySource;
import br.com.leme.transaction.Rule;
import br.com.leme.transaction.RuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Categoriza as transações sem categoria, nesta ordem:
 * 1. regras que o usuário criou ("lembrar para as próximas");
 * 2. IA (modelo barato, em lotes paralelos), se houver chave;
 * 3. tradução da categoria da Pluggy.
 */
@Service
public class CategorizationService {

    private static final Logger log = LoggerFactory.getLogger(CategorizationService.class);

    static final int MAX_PENDING = 2000;
    static final int BATCH_SIZE = 120;
    static final int PARALLEL_BATCHES = 3;

    private final CategorizationRepository repository;
    private final RuleRepository rules;
    private final AiClassifier ai;

    public CategorizationService(CategorizationRepository repository, RuleRepository rules, AiClassifier ai) {
        this.repository = repository;
        this.rules = rules;
        this.ai = ai;
    }

    /**
     * Sem @Transactional de propósito: as chamadas à IA levam segundos, e segurar uma
     * conexão do banco aberta esse tempo todo esgotaria o pool. Só a gravação final é transacional.
     *
     * @return quantas transações receberam categoria
     */
    public int categorizePending(Integer userId) {
        List<PendingTransaction> pending = repository.findPending(userId, MAX_PENDING);
        if (pending.isEmpty()) {
            return 0;
        }

        Map<String, String> ruleByKey = rules.findByIdUserId(userId).stream()
                .collect(Collectors.toMap(rule -> rule.getId().key(), Rule::getCategory));

        List<CategoryAssignment> assignments = new ArrayList<>();
        List<PendingTransaction> remaining = new ArrayList<>();
        for (PendingTransaction tx : pending) {
            String category = ruleByKey.get(Categories.descriptionKey(tx.description()));
            if (category != null) {
                assignments.add(new CategoryAssignment(tx.id(), category, CategorySource.RULE));
            } else {
                remaining.add(tx);
            }
        }

        Map<String, String> byAi = ai.isAvailable() ? classifyWithAi(remaining) : Map.of();
        for (PendingTransaction tx : remaining) {
            String category = byAi.get(tx.id());
            assignments.add(category != null
                    ? new CategoryAssignment(tx.id(), category, CategorySource.AI)
                    : new CategoryAssignment(tx.id(), Categories.fromPluggy(tx.pluggyCategory(), tx.amount()), CategorySource.PLUGGY));
        }

        return repository.save(userId, assignments);
    }

    /**
     * Lotes de 120 em até 3 threads. As threads recebem só records imutáveis (nada de entidade JPA,
     * que não é thread-safe). Um lote que falha só é registrado: as transações dele caem na Pluggy.
     */
    private Map<String, String> classifyWithAi(List<PendingTransaction> transactions) {
        List<List<PendingTransaction>> batches = new ArrayList<>();
        for (int i = 0; i < transactions.size(); i += BATCH_SIZE) {
            batches.add(transactions.subList(i, Math.min(i + BATCH_SIZE, transactions.size())));
        }

        Map<String, String> result = new HashMap<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(PARALLEL_BATCHES)) {
            List<CompletableFuture<Map<String, String>>> futures = batches.stream()
                    .map(batch -> CompletableFuture.supplyAsync(() -> classifySafely(batch), executor))
                    .toList();
            futures.forEach(future -> result.putAll(future.join()));
        }
        return result;
    }

    private Map<String, String> classifySafely(List<PendingTransaction> batch) {
        try {
            return ai.classify(batch);
        } catch (RuntimeException e) {
            log.warn("Falha ao categorizar um lote de {} transações com IA: {}", batch.size(), e.getMessage());
            return Map.of();
        }
    }
}
