package io.github.jvpgjava.creatingj.inference.domain;

/**
 * Resultado do teste administrativo de um provedor: uma chamada minima so
 * nele, sem fallback. Carrega apenas provedor, modelo testado, status,
 * latencia e o tipo do erro — nunca a chave, o corpo da resposta do
 * provedor nem o conteudo gerado.
 */
public record ProviderTestResult(
        ProviderId provider,
        String model,
        Status status,
        long latencyMs,
        ProviderFailureKind errorKind
) {

    public enum Status {
        OK,
        ERROR
    }

    public static ProviderTestResult ok(ProviderId provider, String model, long latencyMs) {
        return new ProviderTestResult(provider, model, Status.OK, Math.max(0L, latencyMs), null);
    }

    public static ProviderTestResult error(
            ProviderId provider, String model, long latencyMs, ProviderFailureKind errorKind) {
        return new ProviderTestResult(provider, model, Status.ERROR, Math.max(0L, latencyMs),
                errorKind == null ? ProviderFailureKind.BAD_RESPONSE : errorKind);
    }
}
