package io.github.jvpgjava.creatingj.inference.domain;

import java.util.Locale;
import java.util.Optional;

/** Provedores do pool do harness. O slug e o valor exposto na API (providerId). */
public enum ProviderId {
    TRYSTAC("trystac"),
    DEEPSEEK("deepseek"),
    GEMINI("gemini"),
    GROQ("groq"),
    ZAI("zai"),
    KILO("kilo"),
    OPENROUTER("openrouter"),
    CLOUDFLARE("cloudflare");

    private final String slug;

    ProviderId(String slug) {
        this.slug = slug;
    }

    public String slug() {
        return slug;
    }

    public static Optional<ProviderId> fromSlug(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String norm = raw.trim().toLowerCase(Locale.ROOT).replace(".", "").replace("-", "").replace("_", "");
        for (ProviderId id : values()) {
            if (id.slug.replace("-", "").equals(norm) || id.name().equalsIgnoreCase(norm)) {
                return Optional.of(id);
            }
        }
        return Optional.empty();
    }
}
