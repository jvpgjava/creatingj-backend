package io.github.jvpgjava.creatingj.memory.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MemoryImportParser {

    public static final int MAX_IMPORT_BATCH = 100;

    private static final Pattern HEADING_PATTERN = Pattern.compile("^#{1,6}\\s+(.+)$");
    private static final Pattern BULLET_PATTERN = Pattern.compile("^(?:[-*•]|\\d+[.)])\\s+(.+)$");
    private static final Pattern BRACKET_CATEGORY_PATTERN = Pattern.compile("^\\[([A-Za-z_\\-\\s]{2,24})]\\s*(.+)$");
    private static final Pattern BOLD_TITLE_PATTERN = Pattern.compile("^\\*{2}([^*]{2,80})\\*{2}\\s*[:\\-–]\\s*(.+)$");

    private static final Pattern BEARER_PATTERN = Pattern.compile("(?i)Bearer\\s+[A-Za-z0-9._\\-]{12,}");
    private static final Pattern SK_TOKEN_PATTERN = Pattern.compile(
            "\\b(?:sk|pk|rk|ghp|gho|glpat|xoxb|AIza)[A-Za-z0-9_\\-]{12,}\\b"
    );
    private static final Pattern SECRET_ASSIGN_PATTERN = Pattern.compile(
            "(?i)\\b(api[_-]?key|token|secret|password|passwd|private[_-]?key)\\s*[:=]\\s*\\S+"
    );

    public record ParsedCandidate(
            MemoryCategory category,
            String title,
            String content,
            boolean enabled
    ) {
    }

    private MemoryImportParser() {
    }

    public static List<ParsedCandidate> parseFreeTextOrMarkdown(String rawText, MemoryCategory defaultCategory) {
        if (rawText == null || rawText.isBlank()) {
            return List.of();
        }
        MemoryCategory activeCategory = defaultCategory == null ? MemoryCategory.GENERAL : defaultCategory;
        List<ParsedCandidate> results = new ArrayList<>();
        String[] lines = rawText.replace("\r\n", "\n").replace('\r', '\n').split("\n");

        for (String rawLine : lines) {
            if (results.size() >= MAX_IMPORT_BATCH) {
                break;
            }
            String trimmed = rawLine.trim();
            if (trimmed.isEmpty() || trimmed.equals("---") || trimmed.equals("```") || trimmed.startsWith("```")) {
                continue;
            }

            Matcher headingMatcher = HEADING_PATTERN.matcher(trimmed);
            if (headingMatcher.matches()) {
                MemoryCategory headingCategory = detectCategoryFromHeading(headingMatcher.group(1));
                if (headingCategory != null) {
                    activeCategory = headingCategory;
                }
                continue;
            }

            if (trimmed.endsWith(":") && trimmed.length() <= 40) {
                MemoryCategory headingCategory = detectCategoryFromHeading(trimmed.substring(0, trimmed.length() - 1));
                if (headingCategory != null) {
                    activeCategory = headingCategory;
                    continue;
                }
            }

            String itemText = trimmed;
            Matcher bulletMatcher = BULLET_PATTERN.matcher(trimmed);
            if (bulletMatcher.matches()) {
                itemText = bulletMatcher.group(1).trim();
            }

            if (itemText.length() < 4) {
                continue;
            }

            MemoryCategory itemCategory = activeCategory;
            Matcher bracketMatcher = BRACKET_CATEGORY_PATTERN.matcher(itemText);
            if (bracketMatcher.matches()) {
                itemCategory = MemoryCategory.parseOrDefault(bracketMatcher.group(1));
                itemText = bracketMatcher.group(2).trim();
            }

            String title = null;
            Matcher boldTitleMatcher = BOLD_TITLE_PATTERN.matcher(itemText);
            if (boldTitleMatcher.matches()) {
                title = boldTitleMatcher.group(1).trim();
                itemText = boldTitleMatcher.group(2).trim();
            } else {
                int colonIndex = itemText.indexOf(':');
                if (colonIndex > 2 && colonIndex <= 42) {
                    String prefix = itemText.substring(0, colonIndex).trim();
                    MemoryCategory prefixCat = detectCategoryFromHeading(prefix);
                    if (prefixCat != null) {
                        itemCategory = prefixCat;
                        String remainder = itemText.substring(colonIndex + 1).trim();
                        if (!remainder.isEmpty()) {
                            itemText = remainder;
                        }
                    } else {
                        title = prefix;
                    }
                }
            }

            String safeContent = redactSecrets(itemText);
            if (safeContent.length() < 4) {
                continue;
            }
            String safeTitle = title == null ? UserMemory.deriveTitle(safeContent) : redactSecrets(title);
            results.add(new ParsedCandidate(itemCategory, safeTitle, safeContent, true));
        }

        return List.copyOf(results);
    }

    public static String redactSecrets(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String out = BEARER_PATTERN.matcher(raw).replaceAll("Bearer [REDACTED]");
        out = SK_TOKEN_PATTERN.matcher(out).replaceAll("[REDACTED_KEY]");
        out = SECRET_ASSIGN_PATTERN.matcher(out).replaceAll("$1=[REDACTED]");
        return out.trim();
    }

    private static MemoryCategory detectCategoryFromHeading(String heading) {
        if (heading == null || heading.isBlank()) {
            return null;
        }
        String lower = heading.trim().toLowerCase(Locale.ROOT);
        if (lower.contains("perfil") || lower.contains("profile")
                || lower.contains("sobre mim") || lower.contains("about")) {
            return MemoryCategory.PROFILE;
        }
        if (lower.contains("prefer") || lower.contains("estilo")
                || lower.contains("style") || lower.contains("tom")) {
            return MemoryCategory.PREFERENCE;
        }
        if (lower.contains("stack") || lower.contains("tecnolog")
                || lower.contains("linguag") || lower.contains("tech")) {
            return MemoryCategory.STACK;
        }
        if (lower.contains("projet") || lower.contains("project") || lower.contains("repo")) {
            return MemoryCategory.PROJECT_FACT;
        }
        if (lower.contains("workflow") || lower.contains("fluxo")
                || lower.contains("process") || lower.contains("padra")) {
            return MemoryCategory.WORKFLOW;
        }
        if (lower.contains("geral") || lower.contains("general")
                || lower.contains("outr") || lower.contains("memor")) {
            return MemoryCategory.GENERAL;
        }
        return null;
    }
}
