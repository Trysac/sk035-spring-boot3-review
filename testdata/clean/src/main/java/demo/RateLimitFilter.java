package demo;

import org.springframework.stereotype.Component;

@Component
public class RateLimitFilter {

    public boolean allow(String client) {
        return true;
    }
}
