package io.github.jvpgjava.creatingj.project.domain;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.identity.domain.UserId;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Locale;

public record ProjectRule(
        ProjectRuleId id,
        ProjectId projectId,
        UserId ownerUserId,
        ProjectRuleCategory category,
        String title,
        String content,
        int priority,
        boolean enabled,
        String contentHash,
        Instant createdAt,
        Instant updatedAt
) {

    public static final int MAX_TITLE_LENGTH = 140;
    public static final int MAX_CONTENT_LENGTH = 1600;
    public static final int DEFAULT_PRIORITY = 100;
    public static final int MIN_PRIORITY = 1;
    public static final int MAX_PRIORITY = 1000;

    public ProjectRule {
        if (id == null || projectId == null || ownerUserId == null || createdAt == null || updatedAt == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Campos obrigatorios da regra do projeto ausentes.");
        }
        category = category == null ? ProjectRuleCategory.BUSINESS_INVARIANT : category;
        if (title == null || title.isBlank() || title.trim().length() > MAX_TITLE_LENGTH) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Titulo da regra do projeto invalido.");
        }
        if (content == null || content.isBlank() || content.trim().length() > MAX_CONTENT_LENGTH) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Conteudo da regra do projeto invalido.");
        }
        title = title.trim();
        content = content.trim();
        priority = Math.max(MIN_PRIORITY, Math.min(MAX_PRIORITY, priority));
        contentHash = (contentHash == null || contentHash.isBlank())
                ? computeHash(category, title, content)
                : contentHash.trim();
    }

    public static ProjectRule create(
            ProjectRuleId id,
            ProjectId projectId,
            UserId ownerUserId,
            ProjectRuleCategory category,
            String title,
            String content,
            Integer priority,
            Instant now
    ) {
        ProjectRuleCategory effectiveCategory = category == null
                ? ProjectRuleCategory.BUSINESS_INVARIANT
                : category;
        int effectivePriority = priority == null ? DEFAULT_PRIORITY : priority;
        String hash = computeHash(effectiveCategory, title == null ? "" : title.trim(),
                content == null ? "" : content.trim());
        return new ProjectRule(
                id,
                projectId,
                ownerUserId,
                effectiveCategory,
                title,
                content,
                effectivePriority,
                true,
                hash,
                now,
                now
        );
    }

    public ProjectRule update(
            ProjectRuleCategory newCategory,
            String newTitle,
            String newContent,
            Integer newPriority,
            Boolean newEnabled,
            Instant now
    ) {
        ProjectRuleCategory effCat = newCategory == null ? category : newCategory;
        String effTitle = (newTitle == null || newTitle.isBlank()) ? title : newTitle.trim();
        String effContent = (newContent == null || newContent.isBlank()) ? content : newContent.trim();
        int effPriority = newPriority == null ? priority : newPriority;
        boolean effEnabled = newEnabled == null ? enabled : newEnabled;
        return new ProjectRule(
                id,
                projectId,
                ownerUserId,
                effCat,
                effTitle,
                effContent,
                effPriority,
                effEnabled,
                computeHash(effCat, effTitle, effContent),
                createdAt,
                now
        );
    }

    public static String computeHash(ProjectRuleCategory category, String title, String content) {
        String canonical = (category == null ? ProjectRuleCategory.BUSINESS_INVARIANT : category).name()
                + "|" + title.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim()
                + "|" + content.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(canonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 indisponivel", ex);
        }
    }
}
