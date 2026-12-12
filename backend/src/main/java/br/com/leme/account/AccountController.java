package br.com.leme.account;

import br.com.leme.web.CurrentUserId;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
class AccountController {

    private final AccountService accountService;

    AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/accounts")
    List<AccountResponse> accounts(@CurrentUserId Integer userId) {
        return accountService.accounts(userId);
    }

    @GetMapping("/items")
    List<ItemResponse> items(@CurrentUserId Integer userId) {
        return accountService.items(userId);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    ItemResponse addItem(@CurrentUserId Integer userId, @Valid @RequestBody AddItemRequest request) {
        return accountService.addItem(userId, request);
    }

    @DeleteMapping("/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeItem(@CurrentUserId Integer userId, @PathVariable String itemId) {
        accountService.removeItem(userId, itemId);
    }
}
