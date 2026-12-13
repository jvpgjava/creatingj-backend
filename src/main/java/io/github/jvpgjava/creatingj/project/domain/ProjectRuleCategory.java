package io.github.jvpgjava.creatingj.project.domain;

import java.util.Locale;

public enum ProjectRuleCategory {
    BUSINESS_INVARIANT("Invariante de Negocio"),
    ARCHITECTURE_RULE("Arquitetura"),
    CLEAN_CODE("Qualidade e Clean Code"),
    DOMAIN_GLOSSARY("Glossario de Dominio"),
    SECURITY_POLICY("Seguranca"),
    FORBIDDEN_PATTERN("Padrao Proibido");

    private final String label;

    ProjectRuleCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static ProjectRuleCategory parseOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return BUSINESS_INVARIANT;
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        return switch (norm) {
            case "BUSINESS_INVARIANT", "BUSINESS", "REGRA_DE_NEGOCIO", "NEGOCIO", "DOMAIN_RULE" -> BUSINESS_INVARIANT;
            case "ARCHITECTURE_RULE", "ARCHITECTURE", "ARQUITETURA" -> ARCHITECTURE_RULE;
            case "CLEAN_CODE", "CODE_QUALITY", "QUALIDADE", "STYLE", "PADRAO_DE_CODIGO" -> CLEAN_CODE;
            case "DOMAIN_GLOSSARY", "GLOSSARY", "GLOSSARIO" -> DOMAIN_GLOSSARY;
            case "SECURITY_POLICY", "SECURITY", "SEGURANCA" -> SECURITY_POLICY;
            case "FORBIDDEN_PATTERN", "FORBIDDEN", "PROIBIDO", "ANTI_PATTERN" -> FORBIDDEN_PATTERN;
            default -> BUSINESS_INVARIANT;
        };
    }
}
