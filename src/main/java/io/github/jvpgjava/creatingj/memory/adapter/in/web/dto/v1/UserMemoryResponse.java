package io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1;

import java.time.Instant;

public record UserMemoryResponse(
        String id,
        String category,
        String title,
        String content,
        String source,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {
}
