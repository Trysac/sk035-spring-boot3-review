package demo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public class NoteRequest {

    @NotBlank
    private String title;

    @Size(max = 2000)
    private String body;

    private List<String> tags;

    public String getTitle() {
        return title;
    }
}
