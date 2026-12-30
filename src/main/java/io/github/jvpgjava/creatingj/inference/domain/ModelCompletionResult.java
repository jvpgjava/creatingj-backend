package io.github.jvpgjava.creatingj.inference.domain;

/**
 * Resultado de uma geracao com o modelo e o provedor que realmente
 * responderam (apos roteamento/fallback do harness). providerId e o slug
 * do provedor (ex.: "trystac", "groq"); pode ser nulo em fakes antigos.
 */
public record ModelCompletionResult(
        String content,
        String modelId,
        String finishReason,
        TokenUsage usage,
        String providerId
) {

    public ModelCompletionResult(String content, String modelId, String finishReason, TokenUsage usage) {
        this(content, modelId, finishReason, usage, null);
    }

    public ModelCompletionResult withProvider(String providerSlug, String actualModelId) {
        return new ModelCompletionResult(
                content,
                actualModelId == null || actualModelId.isBlank() ? modelId : actualModelId,
                finishReason,
                usage == null ? TokenUsage.empty() : usage,
                providerSlug);
    }
}
