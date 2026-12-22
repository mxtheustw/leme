package br.com.leme.account;

import br.com.leme.pluggy.PluggyClient;
import br.com.leme.pluggy.PluggyException;
import br.com.leme.pluggy.PluggyItem;
import br.com.leme.user.UserRepository;
import br.com.leme.demo.DemoGuard;
import br.com.leme.web.ConflictException;
import br.com.leme.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class AccountService {

    private final AccountRepository accounts;
    private final ItemRepository items;
    private final UserRepository users;
    private final PluggyClient pluggy;
    private final DemoGuard demo;

    public AccountService(AccountRepository accounts, ItemRepository items, UserRepository users, PluggyClient pluggy,
                          DemoGuard demo) {
        this.accounts = accounts;
        this.items = items;
        this.users = users;
        this.pluggy = pluggy;
        this.demo = demo;
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> accounts(Integer userId) {
        return accounts.findByUserIdOrderByTypeAscNameAsc(userId).stream().map(AccountResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ItemResponse> items(Integer userId) {
        return items.findByUserIdOrderByCreatedAt(userId).stream().map(ItemResponse::from).toList();
    }

    /** Liga um banco: confere o item na Pluggy e grava. Se já estiver ligado a este usuário, devolve o existente. */
    @Transactional
    public ItemResponse addItem(Integer userId, AddItemRequest request) {
        demo.requireRealAccount(userId, "conectar bancos");
        String itemId = request.itemId().toLowerCase();
        Optional<Item> existing = items.findById(itemId);
        if (existing.isPresent()) {
            if (!existing.get().getUser().getId().equals(userId)) {
                throw new ConflictException("Essa conexão já está ligada a outro usuário.");
            }
            return ItemResponse.from(existing.get());
        }

        PluggyItem pluggyItem = findOnPluggy(itemId);
        String label = request.label() != null && !request.label().isBlank()
                ? request.label().trim()
                : pluggyItem.connector() == null ? null : pluggyItem.connector().name();
        Item item = items.save(new Item(itemId, users.getReferenceById(userId), label));
        return ItemResponse.from(item);
    }

    @Transactional
    public void removeItem(Integer userId, String itemId) {
        demo.requireRealAccount(userId, "remover bancos");
        if (items.deleteByIdAndUserId(itemId, userId) == 0) {
            throw new NotFoundException("Conexão não encontrada.");
        }
    }

    private PluggyItem findOnPluggy(String itemId) {
        try {
            return pluggy.getItem(itemId);
        } catch (PluggyException e) {
            if (e.isClientError()) {
                throw new IllegalArgumentException("A Pluggy não encontrou esse item. Confira o ID no Meu Pluggy.");
            }
            throw e;
        }
    }
}
