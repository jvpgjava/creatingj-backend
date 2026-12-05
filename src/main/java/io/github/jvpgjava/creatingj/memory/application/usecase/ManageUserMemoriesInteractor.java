package io.github.jvpgjava.creatingj.memory.application.usecase;

import io.github.jvpgjava.creatingj.audit.application.port.out.AuditPort;
import io.github.jvpgjava.creatingj.audit.domain.AuditAction;
import io.github.jvpgjava.creatingj.audit.domain.AuditEvent;
import io.github.jvpgjava.creatingj.common.application.port.out.ClockPort;
import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.common.domain.PromptSecurityGuard;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.memory.application.port.in.LoadUserMemoryContextUseCase;
import io.github.jvpgjava.creatingj.memory.application.port.in.ManageUserMemoriesUseCase;
import io.github.jvpgjava.creatingj.memory.application.port.out.UserMemoryStorePort;
import io.github.jvpgjava.creatingj.memory.domain.MemoryCategory;
import io.github.jvpgjava.creatingj.memory.domain.MemoryId;
import io.github.jvpgjava.creatingj.memory.domain.MemoryImportParser;
import io.github.jvpgjava.creatingj.memory.domain.MemorySource;
import io.github.jvpgjava.creatingj.memory.domain.UserMemory;
import io.github.jvpgjava.creatingj.memory.domain.UserMemoryContextFormatter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ManageUserMemoriesInteractor implements ManageUserMemoriesUseCase, LoadUserMemoryContextUseCase {

    private final UserMemoryStorePort memoryStore;
    private final AuditPort auditPort;
    private final ClockPort clock;

    public ManageUserMemoriesInteractor(
            UserMemoryStorePort memoryStore,
            AuditPort auditPort,
            ClockPort clock
    ) {
        this.memoryStore = memoryStore;
        this.auditPort = auditPort;
        this.clock = clock;
    }

    @Override
    public MemoryListResult list(UserId actorUserId) {
        List<UserMemory> items = memoryStore.findByOwner(actorUserId);
        int enabled = (int) items.stream().filter(UserMemory::enabled).count();
        return new MemoryListResult(items, enabled, UserMemory.MAX_MEMORIES_PER_USER);
    }

    @Override
    public UserMemory create(CreateCommand command) {
        if (command == null || command.actorUserId() == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Dados de memoria obrigatorios.");
        }
        long existingCount = memoryStore.countByOwner(command.actorUserId());
        if (existingCount >= UserMemory.MAX_MEMORIES_PER_USER) {
            throw new DomainException(
                    ErrorCode.CONFLICT,
                    "Limite maximo de " + UserMemory.MAX_MEMORIES_PER_USER + " memorias atingido na conta."
            );
        }

        String safeContent = UserMemory.normalizeContent(MemoryImportParser.redactSecrets(command.content()));
        String safeTitle = command.title() == null ? null : MemoryImportParser.redactSecrets(command.title());
        ensureSafeMemoryText(command.actorUserId(), safeTitle, safeContent);

        String hash = UserMemory.computeContentHash(safeContent);
        if (memoryStore.findByOwnerAndContentHash(command.actorUserId(), hash).isPresent()) {
            throw new DomainException(ErrorCode.CONFLICT, "Ja existe uma memoria identica salva nesta conta.");
        }

        Instant now = clock.now();
        UserMemory created = memoryStore.save(UserMemory.create(
                command.actorUserId(),
                command.category(),
                safeTitle,
                safeContent,
                command.source() == null ? MemorySource.MANUAL : command.source(),
                command.enabled(),
                now
        ));

        auditPort.record(AuditEvent.of(
                UUID.randomUUID(),
                command.actorUserId().value(),
                created.id().value(),
                AuditAction.MEMORY_CREATED,
                "SUCCESS",
                "category=" + created.category().name() + " source=" + created.source().name(),
                now
        ));
        return created;
    }

    @Override
    public UserMemory update(UpdateCommand command) {
        if (command == null || command.actorUserId() == null || command.memoryId() == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Dados de atualizacao de memoria obrigatorios.");
        }
        UserMemory existing = memoryStore.findByIdAndOwner(command.memoryId(), command.actorUserId())
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Memoria nao encontrada."));

        String nextContent = command.content() == null
                ? null
                : UserMemory.normalizeContent(MemoryImportParser.redactSecrets(command.content()));
        String nextTitle = command.title() == null
                ? null
                : MemoryImportParser.redactSecrets(command.title());
        if (nextContent != null || nextTitle != null) {
            ensureSafeMemoryText(
                    command.actorUserId(),
                    nextTitle == null ? existing.title() : nextTitle,
                    nextContent == null ? existing.content() : nextContent
            );
        }

        if (nextContent != null) {
            String nextHash = UserMemory.computeContentHash(nextContent);
            var duplicate = memoryStore.findByOwnerAndContentHash(command.actorUserId(), nextHash);
            if (duplicate.isPresent() && !duplicate.get().id().equals(existing.id())) {
                throw new DomainException(ErrorCode.CONFLICT, "Ja existe outra memoria com o mesmo conteudo.");
            }
        }

        UserMemory updated = existing.update(
                command.category(),
                nextTitle,
                nextContent,
                command.enabled(),
                clock.now()
        );
        return memoryStore.save(updated);
    }

    @Override
    public void delete(UserId actorUserId, MemoryId memoryId) {
        boolean deleted = memoryStore.deleteByIdAndOwner(memoryId, actorUserId);
        if (!deleted) {
            throw new DomainException(ErrorCode.NOT_FOUND, "Memoria nao encontrada.");
        }
        auditPort.record(AuditEvent.of(
                UUID.randomUUID(),
                actorUserId.value(),
                memoryId.value(),
                AuditAction.MEMORY_DELETED,
                "SUCCESS",
                "memoryId=" + memoryId,
                clock.now()
        ));
    }

    @Override
    public ImportResult importMemories(ImportCommand command) {
        if (command == null || command.actorUserId() == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Dados de importacao obrigatorios.");
        }
        List<ImportItem> candidates = new ArrayList<>();
        if (command.structuredItems() != null) {
            for (ImportItem item : command.structuredItems()) {
                if (candidates.size() >= MemoryImportParser.MAX_IMPORT_BATCH) {
                    break;
                }
                if (item != null && item.content() != null && !item.content().isBlank()) {
                    candidates.add(item);
                }
            }
        }
        if (command.rawText() != null && !command.rawText().isBlank()
                && candidates.size() < MemoryImportParser.MAX_IMPORT_BATCH) {
            var parsed = MemoryImportParser.parseFreeTextOrMarkdown(command.rawText(), command.defaultCategory());
            for (var p : parsed) {
                if (candidates.size() >= MemoryImportParser.MAX_IMPORT_BATCH) {
                    break;
                }
                candidates.add(new ImportItem(p.category(), p.title(), p.content(), p.enabled()));
            }
        }
        if (candidates.isEmpty()) {
            throw new DomainException(
                    ErrorCode.VALIDATION_ERROR,
                    "Nenhuma memoria valida encontrada para importar. Cole texto, Markdown ou JSON valido."
            );
        }

        List<UserMemory> existing = memoryStore.findByOwner(command.actorUserId());
        Set<String> knownHashes = new HashSet<>();
        for (UserMemory mem : existing) {
            knownHashes.add(mem.contentHash());
        }
        int currentCount = existing.size();
        MemorySource source = command.source() == null ? MemorySource.IMPORTED_TEXT : command.source();
        Instant now = clock.now();

        List<UserMemory> imported = new ArrayList<>();
        int skippedDuplicate = 0;
        int skippedUnsafe = 0;
        int skippedLimit = 0;

        for (ImportItem candidate : candidates) {
            String redactedContent = MemoryImportParser.redactSecrets(candidate.content());
            if (redactedContent.length() < 3) {
                continue;
            }
            String normalizedContent = UserMemory.normalizeContent(redactedContent);
            String redactedTitle = candidate.title() == null
                    ? null
                    : MemoryImportParser.redactSecrets(candidate.title());

            if (isUnsafeMemory(redactedTitle, normalizedContent)) {
                skippedUnsafe++;
                continue;
            }

            String hash = UserMemory.computeContentHash(normalizedContent);
            if (!knownHashes.add(hash)) {
                skippedDuplicate++;
                continue;
            }

            if (currentCount >= UserMemory.MAX_MEMORIES_PER_USER) {
                skippedLimit++;
                continue;
            }

            MemoryCategory category = candidate.category() != null
                    ? candidate.category()
                    : (command.defaultCategory() != null ? command.defaultCategory() : MemoryCategory.GENERAL);

            UserMemory saved = memoryStore.save(UserMemory.create(
                    command.actorUserId(),
                    category,
                    redactedTitle,
                    normalizedContent,
                    source,
                    candidate.enabled(),
                    now
            ));
            imported.add(saved);
            currentCount++;
        }

        if (skippedUnsafe > 0) {
            auditPort.record(AuditEvent.of(
                    UUID.randomUUID(),
                    command.actorUserId().value(),
                    command.actorUserId().value(),
                    AuditAction.GUARDRAIL_TRIGGERED,
                    "FILTERED",
                    "memoryImportSkippedUnsafe=" + skippedUnsafe + " source=" + source.name(),
                    now
            ));
        }
        if (!imported.isEmpty()) {
            auditPort.record(AuditEvent.of(
                    UUID.randomUUID(),
                    command.actorUserId().value(),
                    command.actorUserId().value(),
                    AuditAction.MEMORY_IMPORTED,
                    "SUCCESS",
                    "imported=" + imported.size() + " duplicates=" + skippedDuplicate + " source=" + source.name(),
                    now
            ));
        }

        return new ImportResult(
                imported.size(),
                skippedDuplicate,
                skippedUnsafe,
                skippedLimit,
                List.copyOf(imported)
        );
    }

    @Override
    public String exportMarkdown(UserId actorUserId) {
        return UserMemoryContextFormatter.exportAsMarkdown(memoryStore.findByOwner(actorUserId));
    }

    @Override
    public String formatActiveMemories(UserId ownerUserId, int maxChars) {
        if (ownerUserId == null) {
            return "";
        }
        List<UserMemory> enabled = memoryStore.findEnabledByOwner(ownerUserId);
        return UserMemoryContextFormatter.formatUntrustedUserContext(enabled, maxChars);
    }

    private void ensureSafeMemoryText(UserId actorUserId, String title, String content) {
        if (isUnsafeMemory(title, content)) {
            auditPort.record(AuditEvent.of(
                    UUID.randomUUID(),
                    actorUserId.value(),
                    actorUserId.value(),
                    AuditAction.GUARDRAIL_TRIGGERED,
                    "BLOCKED",
                    "memoryCreateBlocked=true",
                    clock.now()
            ));
            throw new DomainException(
                    ErrorCode.VALIDATION_ERROR,
                    "Conteudo rejeitado pela politica de seguranca (possivel prompt injection ou instrucao maliciosa)."
            );
        }
    }

    private static boolean isUnsafeMemory(String title, String content) {
        String combined = (title == null ? "" : title + "\n") + (content == null ? "" : content);
        return PromptSecurityGuard.inspectInput(combined).blocked();
    }
}
