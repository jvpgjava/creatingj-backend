package io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1;

import jakarta.validation.constraints.Size;

import java.util.List;

public record ImportUserMemoriesRequest(
        @Size(max = 32)
        String source,
        @Size(max = 32)
        String defaultCategory,
        @Size(max = 60000)
        String rawText,
        List<ImportMemoryItemRequest> items
) {
    public record ImportMemoryItemRequest(
            @Size(max = 32)
            String category,
            @Size(max = 140)
            String title,
            @Size(max = 1200)
            String content,
            Boolean enabled
    ) {
    }
}
