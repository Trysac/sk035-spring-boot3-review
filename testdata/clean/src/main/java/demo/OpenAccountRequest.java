package demo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OpenAccountRequest(
        @NotBlank @Size(max = 80) String owner,
        @Size(max = 10) java.util.List<@Size(max = 20) String> labels) {
}
