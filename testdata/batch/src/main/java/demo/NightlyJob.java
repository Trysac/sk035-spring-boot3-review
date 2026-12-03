package demo;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class NightlyJob {

    private final JobRepository repository;

    public NightlyJob(JobRepository repository) {
        this.repository = repository;
    }

    @Transactional
    private void cleanup() {
        repository.deleteOld();
    }
}
