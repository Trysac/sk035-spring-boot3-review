package demo;

import java.util.List;

public class Summary {

    public int count(List<Account> accounts) {
        int n = 0;
        for (Account a : accounts) {
            n += a.hashCode() > 0 ? 1 : 0;
        }
        return n;
    }
}
