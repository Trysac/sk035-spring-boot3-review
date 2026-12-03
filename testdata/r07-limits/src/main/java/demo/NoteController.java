package demo;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

@RestController
public class NoteController {

    private final NoteService service;

    public NoteController(NoteService service) {
        this.service = service;
    }

    @PostMapping("/notes")
    public Note create(@RequestHeader("Idempotency-Key") String key, @Valid @RequestBody NoteRequest request) {
        return service.create(key, request);
    }

    @PostMapping("/notes/import")
    public int importRaw(@RequestHeader("Idempotency-Key") String key, @RequestBody String body) {
        return service.importRaw(key, body);
    }

    @PostMapping("/notes/draft")
    public Note draft(@RequestHeader("Idempotency-Key") String key, @RequestBody NoteRequest request) {
        return service.draft(key, request);
    }
}
