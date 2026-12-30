package io.github.jvpgjava.creatingj.inference.domain;

import java.util.Locale;

/**
 * Preferencia de roteamento escolhida pelo usuario na mensagem.
 * PRIVATE (Privado) forca somente provedores que nao treinam com os dados.
 */
public enum RoutingPreference {
    AUTO,
    FAST,
    QUALITY,
    PRIVATE;

    public static RoutingPreference parseOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return AUTO;
        }
        String norm = raw.trim().toLowerCase(Locale.ROOT)
                .replace("á", "a").replace("à", "a");
        return switch (norm) {
            case "fast", "rapido", "speed", "veloz" -> FAST;
            case "quality", "qualidade", "best", "melhor" -> QUALITY;
            case "private", "privado", "privacidade", "privacy", "sensivel" -> PRIVATE;
            default -> AUTO;
        };
    }
}
