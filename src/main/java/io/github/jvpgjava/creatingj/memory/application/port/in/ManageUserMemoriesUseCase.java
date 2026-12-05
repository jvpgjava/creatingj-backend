package io.github.jvpgjava.creatingj.memory.application.port.in;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.memory.domain.MemoryCategory;
import io.github.jvpgjava.creatingj.memory.domain.MemoryId;
import io.github.jvpgjava.creatingj.memory.domain.MemorySource;
import io.github.jvpgjava.creatingj.memory.domain.UserMemory;

import java.util.List;

public interface ManageUserMemoriesUseCase {

    record MemoryListResult(
            List<UserMemory> items,
            int enabledCount,
            int maxAllowed
    ) {
    }

    record CreateCommand(
            UserId actorUserId,
            MemoryCategory category,
            String title,
            String content,
            MemorySource source,
            boolean enabled
    ) {
    }

    record UpdateCommand(
            UserId actorUserId,
            MemoryId memoryId,
            MemoryCategory category,
            String title,
            String content,
            Boolean enabled
    ) {
    }

    record ImportItem(
            MemoryCategory category,
            String title,
            String content,
            boolean enabled
    ) {
    }

    record ImportCommand(
            UserId actorUserId,
            MemorySource source,
            MemoryCategory defaultCategory,
            String rawText,
            List<ImportItem> structuredItems
    ) {
    }

    record ImportResult(
            int importedCount,
            int skippedDuplicateCount,
            int skippedUnsafeCount,
            int skippedLimitCount,
            List<UserMemory> imported
    ) {
    }

    MemoryListResult list(UserId actorUserId);

    UserMemory create(CreateCommand command);

    UserMemory update(UpdateCommand command);

    void delete(UserId actorUserId, MemoryId memoryId);

    ImportResult importMemories(ImportCommand command);

    String exportMarkdown(UserId actorUserId);
}
