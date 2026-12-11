package br.com.leme.transaction;

import br.com.leme.web.CurrentUserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
class TransactionController {

    private final TransactionService transactionService;

    TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    /** Ex.: GET /api/transactions?q=ifood&category=Alimentação&from=2026-12-01&to=2027-01-01 */
    @GetMapping("/transactions")
    List<TransactionRow> list(
            @CurrentUserId Integer userId,
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "account", required = false) String accountId,
            @RequestParam(defaultValue = "100")
            @Min(value = 1, message = "O limite mínimo é 1.")
            @Max(value = 500, message = "O limite máximo é 500.") int limit) {
        return transactionService.list(userId, query, category, from, to, accountId, limit);
    }

    @PatchMapping("/transactions/{id}/category")
    CategoryChangeResponse setCategory(@CurrentUserId Integer userId, @PathVariable String id,
                                       @Valid @RequestBody SetCategoryRequest request) {
        return transactionService.setCategory(userId, id, request);
    }

    @GetMapping("/categories")
    List<String> categories() {
        return Categories.ALL;
    }
}
