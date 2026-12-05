package io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1;

import java.util.List;

public record UserMemoriesResponse(
        List<UserMemoryResponse> items,
        int enabledCount,
        int maxAllowed
) {
}
