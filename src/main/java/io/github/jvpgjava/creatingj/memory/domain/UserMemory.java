package io.github.jvpgjava.creatingj.memory.domain;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.identity.domain.UserId;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

public record UserMemory(
        MemoryId id,
        UserId ownerUserId,
        MemoryCategory category,
        String title,
        String content,
        MemorySource source,
        boolean enabled,
        String contentHash,
        Instant createdAt,
        Instant updatedAt
) {

    public static final int MAX_TITLE_LENGTH = 140;
    public static final int MAX_CONTENT_LENGTH = 1200;
    public static final int MAX_MEMORIES_PER_USER = 200;

    public UserMemory {
        if (id == null || ownerUserId == null || category == null || source == null
                || createdAt == null || updatedAt == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Campos obrigatorios de memoria ausentes.");
        }
        title = normalizeTitle(title, content);
        content = normalizeContent(content);
        if (contentHash == null || contentHash.isBlank()) {
            contentHash = computeContentHash(content);
        }
    }

    public static UserMemory create(
            UserId ownerUserId,
            MemoryCategory category,
            String title,
            String content,
            MemorySource source,
            boolean enabled,
            Instant now
    ) {
        String normalizedContent = normalizeContent(content);
        String normalizedTitle = normalizeTitle(title, normalizedContent);
        return new UserMemory(
                MemoryId.random(),
                ownerUserId,
                category == null ? MemoryCategory.GENERAL : category,
                normalizedTitle,
                normalizedContent,
                source == null ? MemorySource.MANUAL : source,
                enabled,
                computeContentHash(normalizedContent),
                now,
                now
        );
    }

    public UserMemory update(
            MemoryCategory nextCategory,
            String nextTitle,
            String nextContent,
            Boolean nextEnabled,
            Instant now
    ) {
        MemoryCategory resolvedCategory = nextCategory == null ? this.category : nextCategory;
        String resolvedContent = nextContent == null ? this.content : normalizeContent(nextContent);
        String resolvedTitle = nextTitle == null ? this.title : normalizeTitle(nextTitle, resolvedContent);
        boolean resolvedEnabled = nextEnabled == null ? this.enabled : nextEnabled;
        return new UserMemory(
                this.id,
                this.ownerUserId,
                resolvedCategory,
                resolvedTitle,
                resolvedContent,
                this.source,
                resolvedEnabled,
                computeContentHash(resolvedContent),
                this.createdAt,
                now
        );
    }

    public static String normalizeContent(String raw) {
        if (raw == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Conteudo da memoria obrigatorio.");
        }
        String collapsed = raw.replace('\r', ' ')
                .replace('\n', ' ')
                .replaceAll("\\s+", " ")
                .trim();
        if (collapsed.isEmpty()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Conteudo da memoria obrigatorio.");
        }
        if (collapsed.length() > MAX_CONTENT_LENGTH) {
            return collapsed.substring(0, MAX_CONTENT_LENGTH).trim();
        }
        return collapsed;
    }

    public static String normalizeTitle(String rawTitle, String fallbackContent) {
        String candidate = (rawTitle == null || rawTitle.isBlank())
                ? deriveTitle(fallbackContent)
                : rawTitle.replace('\r', ' ').replace('\n', ' ').replaceAll("\\s+", " ").trim();
        if (candidate.isEmpty()) {
            candidate = "Memoria";
        }
        return candidate.length() > MAX_TITLE_LENGTH
                ? candidate.substring(0, MAX_TITLE_LENGTH).trim()
                : candidate;
    }

    public static String deriveTitle(String content) {
        if (content == null || content.isBlank()) {
            return "Memoria";
        }
        String clean = content.replace('\r', ' ').replace('\n', ' ').replaceAll("\\s+", " ").trim();
        int colon = clean.indexOf(':');
        if (colon > 2 && colon <= 48) {
            return clean.substring(0, colon).trim();
        }
        if (clean.length() <= 64) {
            return clean;
        }
        int lastSpace = clean.lastIndexOf(' ', 64);
        return (lastSpace > 16 ? clean.substring(0, lastSpace) : clean.substring(0, 64)).trim() + "...";
    }

    public static String computeContentHash(String normalizedContent) {
        String canonical = normalizedContent == null ? "" : normalizedContent.trim().toLowerCase(Locale.ROOT);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 indisponivel", ex);
        }
    }
}
