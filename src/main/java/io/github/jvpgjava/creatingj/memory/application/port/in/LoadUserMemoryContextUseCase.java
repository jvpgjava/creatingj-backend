package io.github.jvpgjava.creatingj.memory.application.port.in;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.memory.domain.UserMemoryContextFormatter;

public interface LoadUserMemoryContextUseCase {

    LoadUserMemoryContextUseCase NOOP = (ownerUserId, maxChars) -> "";

    String formatActiveMemories(UserId ownerUserId, int maxChars);

    default String formatActiveMemories(UserId ownerUserId) {
        return formatActiveMemories(ownerUserId, UserMemoryContextFormatter.DEFAULT_MAX_CONTEXT_CHARS);
    }
}
