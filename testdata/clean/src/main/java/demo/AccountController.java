package demo;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {

    private final AccountService service;
    private final IdempotencyStore store;

    public AccountController(AccountService service, IdempotencyStore store) {
        this.service = service;
        this.store = store;
    }

    @GetMapping("/accounts")
    public Page<Account> list(Pageable pageable) {
        return service.page(pageable);
    }

    @PostMapping("/accounts")
    public Account open(@RequestHeader("Idempotency-Key") String key, @Valid @RequestBody OpenAccountRequest request) {
        return store.once(key, () -> service.open(request));
    }
}
