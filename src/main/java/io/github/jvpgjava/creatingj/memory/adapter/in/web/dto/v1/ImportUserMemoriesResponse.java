package io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1;

import java.util.List;

public record ImportUserMemoriesResponse(
        int importedCount,
        int skippedDuplicateCount,
        int skippedUnsafeCount,
        int skippedLimitCount,
        List<UserMemoryResponse> imported
) {
}
