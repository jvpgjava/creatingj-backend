package io.github.jvpgjava.creatingj.inference.domain;

import java.time.LocalDate;

/** Consumo acumulado de um modelo num dia UTC, vindo do ledger de cota. */
public record ProviderQuotaUsage(
        ProviderId provider,
        String modelId,
        LocalDate dayUtc,
        long requests,
        long promptTokens,
        long completionTokens,
        long failures
) {

    public long totalTokens() {
        return promptTokens + completionTokens;
    }

    public String key() {
        return provider.slug() + ":" + modelId;
    }

    public static ProviderQuotaUsage empty(ProviderModelDescriptor descriptor, LocalDate dayUtc) {
        return new ProviderQuotaUsage(descriptor.provider(), descriptor.modelId(), dayUtc, 0, 0, 0, 0);
    }
}
