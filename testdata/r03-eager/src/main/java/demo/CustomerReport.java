package demo;

import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CustomerReport {

    private final CustomerRepository customers;

    public CustomerReport(CustomerRepository customers) {
        this.customers = customers;
    }

    public int totalInvoices() {
        int total = 0;
        for (Customer c : customers.findAll()) {
            total += c.getInvoices().size();
        }
        return total;
    }
}
