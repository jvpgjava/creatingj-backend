package io.github.jvpgjava.creatingj.memory.domain;

import java.util.Locale;

public enum MemoryCategory {
    PROFILE("Perfil"),
    PREFERENCE("Preferencias"),
    STACK("Stack e Tecnologias"),
    PROJECT_FACT("Projetos"),
    WORKFLOW("Fluxo de Trabalho"),
    GENERAL("Geral");

    private final String label;

    MemoryCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static MemoryCategory parseOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return GENERAL;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        return switch (normalized) {
            case "PROFILE", "PERFIL", "USER", "ABOUT", "SOBRE" -> PROFILE;
            case "PREFERENCE", "PREFERENCES", "PREFERENCIA", "PREFERENCIAS", "STYLE", "ESTILO", "TONE" -> PREFERENCE;
            case "STACK", "TECH", "TECHNOLOGY", "TECHNOLOGIES", "TECNOLOGIAS", "SKILLS" -> STACK;
            case "PROJECT_FACT", "PROJECT", "PROJECTS", "PROJETO", "PROJETOS" -> PROJECT_FACT;
            case "WORKFLOW", "PROCESS", "FLUXO", "FLUXO_DE_TRABALHO", "RULES", "REGRAS" -> WORKFLOW;
            default -> GENERAL;
        };
    }
}
