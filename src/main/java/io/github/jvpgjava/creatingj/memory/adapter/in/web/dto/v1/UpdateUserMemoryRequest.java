package io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1;

import jakarta.validation.constraints.Size;

public record UpdateUserMemoryRequest(
        @Size(max = 32)
        String category,
        @Size(max = 140)
        String title,
        @Size(max = 1200)
        String content,
        Boolean enabled
) {
}
