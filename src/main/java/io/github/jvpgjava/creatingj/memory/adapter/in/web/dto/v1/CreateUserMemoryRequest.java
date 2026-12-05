package io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateUserMemoryRequest(
        @Size(max = 32)
        String category,
        @Size(max = 140)
        String title,
        @NotBlank
        @Size(max = 1200)
        String content,
        Boolean enabled
) {
}
