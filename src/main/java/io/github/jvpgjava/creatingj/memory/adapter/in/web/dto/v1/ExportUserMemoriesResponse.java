package io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1;

import java.time.Instant;
import java.util.List;

public record ExportUserMemoriesResponse(
        String format,
        Instant exportedAt,
        int count,
        String markdown,
        List<UserMemoryResponse> memories
) {
}
