package io.github.jvpgjava.creatingj.memory.domain;

import java.util.Locale;

public enum MemorySource {
    MANUAL,
    IMPORTED_CHATGPT,
    IMPORTED_CLAUDE,
    IMPORTED_GEMINI,
    IMPORTED_MARKDOWN,
    IMPORTED_JSON,
    IMPORTED_TEXT;

    public static MemorySource parseOrDefault(String raw, MemorySource fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        return switch (normalized) {
            case "MANUAL" -> MANUAL;
            case "CHATGPT", "OPENAI", "IMPORTED_CHATGPT" -> IMPORTED_CHATGPT;
            case "CLAUDE", "ANTHROPIC", "IMPORTED_CLAUDE" -> IMPORTED_CLAUDE;
            case "GEMINI", "GOOGLE", "IMPORTED_GEMINI" -> IMPORTED_GEMINI;
            case "MARKDOWN", "MD", "IMPORTED_MARKDOWN" -> IMPORTED_MARKDOWN;
            case "JSON", "IMPORTED_JSON" -> IMPORTED_JSON;
            case "TEXT", "TXT", "IMPORTED_TEXT" -> IMPORTED_TEXT;
            default -> fallback;
        };
    }
}
