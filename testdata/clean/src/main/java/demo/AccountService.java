package demo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository repository;
    private final AuditService audit;

    public AccountService(AccountRepository repository, AuditService audit) {
        this.repository = repository;
        this.audit = audit;
    }

    public void close(long id) {
        audit.record(id);
    }

    @Transactional
    public void archive(long id) {
        repository.deleteById(id);
    }

    public Page<Account> page(Pageable pageable) {
        return repository.findAll(pageable);
    }
}
