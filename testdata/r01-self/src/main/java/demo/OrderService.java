package demo;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final OrderRepository repository;

    public OrderService(OrderRepository repository) {
        this.repository = repository;
    }

    public void process(long id) {
        // the call below goes straight to this object, not through the proxy
        this.audit(id);
        repository.markProcessed(id);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void audit(long id) {
        repository.writeAudit(id);
    }
}
