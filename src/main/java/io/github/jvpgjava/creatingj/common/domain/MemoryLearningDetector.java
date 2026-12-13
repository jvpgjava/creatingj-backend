package io.github.jvpgjava.creatingj.common.domain;

import java.util.Optional;

public final class MemoryLearningDetector {

    private static final int MIN_MESSAGE_LENGTH = 18;
    private static final int MAX_SNIPPET_LENGTH = 110;

    private MemoryLearningDetector() {
    }

    /**
     * Detects when the developer states a lasting business rule, coding convention, or preference
     * and returns a short actionable follow-up suggestion to persist it as a memory or project rule.
     */
    public static Optional<String> detectRuleOrPreferenceSuggestion(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return Optional.empty();
        }
        String trimmed = userMessage.trim();
        if (trimmed.length() < MIN_MESSAGE_LENGTH) {
            return Optional.empty();
        }
        String norm = PromptSecurityGuard.normalize(trimmed);
        boolean isBusinessRule = containsAny(norm,
                "regra de negocio:", "regra do projeto:", "invariante:",
                "aqui nunca podemos", "nunca permita ", "obrigatorio no projeto",
                "padrao do projeto:", "toda api deve", "sempre valide ",
                "decisao arquitetural:", "adr:", "arquitetura definida:");
        boolean isPreference = containsAny(norm,
                "sempre use ", "nunca use ", "aqui nos usamos ", "prefiro que voce ",
                "lembre que ", "nao use mais ", "a partir de agora ",
                "estou aprendendo ", "meu nivel e ", "sou estagiario", "onboarding em ");
        if (!isBusinessRule && !isPreference) {
            return Optional.empty();
        }
        String singleLine = trimmed.replaceAll("\\s+", " ");
        String snippet = singleLine.length() > MAX_SNIPPET_LENGTH
                ? singleLine.substring(0, MAX_SNIPPET_LENGTH - 3) + "..."
                : singleLine;
        if (isBusinessRule) {
            return Optional.of("Salvar como Regra do Projeto: \"" + snippet + "\"");
        }
        return Optional.of("Salvar na Memoria Portatil: \"" + snippet + "\"");
    }

    private static boolean containsAny(String text, String... tokens) {
        for (String token : tokens) {
            if (text.contains(token)) {
                return true;
            }
        }
        return false;
    }
}
