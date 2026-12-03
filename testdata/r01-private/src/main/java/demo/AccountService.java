package demo;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository repository;

    public AccountService(AccountRepository repository) {
        this.repository = repository;
    }

    public void close(long id) {
        archive(id);
    }

    @Transactional
    private void archive(long id) {
        repository.deleteById(id);
    }
}
