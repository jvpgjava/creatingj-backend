package io.github.jvpgjava.creatingj.inference.domain;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;

/**
 * Registro de capacidades de um modelo de um provedor do pool: o que ele
 * sabe fazer (visao/streaming), janela de contexto, teto de saida,
 * qualidade/velocidade relativas (0-100, para o roteador), se tem faixa
 * gratuita utilizavel, postura de privacidade e limites conhecidos
 * (0 = desconhecido/sem teto configurado, nao bloqueia).
 */
public record ProviderModelDescriptor(
        ProviderId provider,
        String modelId,
        boolean vision,
        boolean streaming,
        int contextWindowTokens,
        int maxOutputTokens,
        int qualityScore,
        int speedScore,
        boolean freeTier,
        PrivacyClass privacy,
        long dailyRequestLimit,
        long dailyTokenLimit,
        int requestsPerMinute
) {

    public ProviderModelDescriptor {
        if (provider == null || modelId == null || modelId.isBlank()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Descritor de modelo incompleto.");
        }
        modelId = modelId.trim();
        if (contextWindowTokens < 1024) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Janela de contexto do modelo invalida.");
        }
        if (maxOutputTokens < 1) {
            maxOutputTokens = 4096;
        }
        qualityScore = clampScore(qualityScore);
        speedScore = clampScore(speedScore);
        privacy = privacy == null ? PrivacyClass.UNKNOWN : privacy;
        dailyRequestLimit = Math.max(0L, dailyRequestLimit);
        dailyTokenLimit = Math.max(0L, dailyTokenLimit);
        requestsPerMinute = Math.max(0, requestsPerMinute);
    }

    private static int clampScore(int score) {
        return Math.max(0, Math.min(100, score));
    }

    /** Chave estavel provedor+modelo usada no ledger e no circuit breaker. */
    public String key() {
        return provider.slug() + ":" + modelId;
    }

    public boolean safeForSensitive() {
        return privacy.safeForSensitive();
    }

    public static Builder builder(ProviderId provider, String modelId) {
        return new Builder(provider, modelId);
    }

    public static final class Builder {
        private final ProviderId provider;
        private final String modelId;
        private boolean vision;
        private boolean streaming = true;
        private int contextWindowTokens = 128_000;
        private int maxOutputTokens = 4096;
        private int qualityScore = 60;
        private int speedScore = 60;
        private boolean freeTier;
        private PrivacyClass privacy = PrivacyClass.UNKNOWN;
        private long dailyRequestLimit;
        private long dailyTokenLimit;
        private int requestsPerMinute;

        private Builder(ProviderId provider, String modelId) {
            this.provider = provider;
            this.modelId = modelId;
        }

        public Builder vision(boolean value) { this.vision = value; return this; }
        public Builder streaming(boolean value) { this.streaming = value; return this; }
        public Builder contextWindowTokens(int value) { this.contextWindowTokens = value; return this; }
        public Builder maxOutputTokens(int value) { this.maxOutputTokens = value; return this; }
        public Builder qualityScore(int value) { this.qualityScore = value; return this; }
        public Builder speedScore(int value) { this.speedScore = value; return this; }
        public Builder freeTier(boolean value) { this.freeTier = value; return this; }
        public Builder privacy(PrivacyClass value) { this.privacy = value; return this; }
        public Builder dailyRequestLimit(long value) { this.dailyRequestLimit = value; return this; }
        public Builder dailyTokenLimit(long value) { this.dailyTokenLimit = value; return this; }
        public Builder requestsPerMinute(int value) { this.requestsPerMinute = value; return this; }

        public ProviderModelDescriptor build() {
            return new ProviderModelDescriptor(provider, modelId, vision, streaming, contextWindowTokens,
                    maxOutputTokens, qualityScore, speedScore, freeTier, privacy,
                    dailyRequestLimit, dailyTokenLimit, requestsPerMinute);
        }
    }
}
