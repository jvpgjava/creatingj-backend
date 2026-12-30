package io.github.jvpgjava.creatingj.inference.adapter.out.provider;

import io.github.jvpgjava.creatingj.common.application.port.out.ClockPort;
import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.inference.application.port.out.ProviderPoolPort;
import io.github.jvpgjava.creatingj.inference.application.port.out.ProviderQuotaLedgerPort;
import io.github.jvpgjava.creatingj.inference.domain.ChatRole;
import io.github.jvpgjava.creatingj.inference.domain.ConfiguredProvider;
import io.github.jvpgjava.creatingj.inference.domain.ContextBudgetPolicy;
import io.github.jvpgjava.creatingj.inference.domain.GenerationChunk;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.ModelCompletionResult;
import io.github.jvpgjava.creatingj.inference.domain.ModelProviderException;
import io.github.jvpgjava.creatingj.inference.domain.ProviderCircuitBreaker;
import io.github.jvpgjava.creatingj.inference.domain.ProviderFailureKind;
import io.github.jvpgjava.creatingj.inference.domain.PromptMessage;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;
import io.github.jvpgjava.creatingj.inference.domain.ProviderTestResult;
import io.github.jvpgjava.creatingj.inference.domain.ProviderQuotaUsage;
import io.github.jvpgjava.creatingj.inference.domain.ProviderRouter;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPurpose;
import io.github.jvpgjava.creatingj.inference.domain.TokenEstimator;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Harness de provedores: e o ModelGatewayPort que o resto do backend usa.
 * Roteia entre os provedores configurados por env (so TryStac ja funciona;
 * os demais entram quando a chave existe no env do servidor), respeita
 * privacidade/cota/contexto/circuit breaker, faz fallback para o proximo
 * candidato SOMENTE antes do primeiro token emitido e registra cada
 * tentativa no ledger de cota. O resultado carrega modelo e provedor que
 * realmente responderam.
 */
public final class HarnessModelGatewayAdapter implements ModelGatewayPort, ProviderPoolPort {

    private final List<ProviderEndpoint> endpoints;
    private final ProviderQuotaLedgerPort ledger;
    private final ProviderCircuitBreaker circuitBreaker;
    private final ClockPort clock;

    public HarnessModelGatewayAdapter(
            List<ProviderEndpoint> endpoints,
            ProviderQuotaLedgerPort ledger,
            ProviderCircuitBreaker circuitBreaker,
            ClockPort clock
    ) {
        this.endpoints = endpoints == null ? List.of() : List.copyOf(endpoints);
        this.ledger = ledger;
        this.circuitBreaker = circuitBreaker == null ? new ProviderCircuitBreaker() : circuitBreaker;
        this.clock = clock;
    }

    @Override
    public ModelCompletionResult complete(GenerationRequest request) {
        List<ProviderRouter.RoutedCandidate> candidates = route(request);
        ModelProviderException lastFailure = null;
        for (ProviderRouter.RoutedCandidate candidate : candidates) {
            ProviderModelDescriptor descriptor = candidate.descriptor();
            Instant now = clock.now();
            if (!circuitBreaker.tryAcquire(descriptor.key(), now)) {
                continue;
            }
            GenerationRequest fitted = fittedRequest(request, descriptor);
            if (fitted == null) {
                continue;
            }
            recordAttempt(descriptor, now);
            try {
                ModelCompletionResult result = clientFor(descriptor).complete(fitted);
                circuitBreaker.recordSuccess(descriptor.key());
                recordOutcome(descriptor, now, usageOrEstimate(result, fitted), true);
                return result.withProvider(descriptor.provider().slug(), result.modelId());
            } catch (ModelProviderException ex) {
                recordFailure(descriptor, now, ex);
                lastFailure = ex;
                if (!isFallbackable(ex)) {
                    throw ex;
                }
            }
        }
        throw lastFailure != null ? lastFailure : noCandidate(request);
    }

    @Override
    public ModelCompletionResult stream(
            GenerationRequest request,
            Consumer<GenerationChunk> onChunk,
            BooleanSupplier cancelled
    ) {
        List<ProviderRouter.RoutedCandidate> candidates = route(request);
        ModelProviderException lastFailure = null;
        for (ProviderRouter.RoutedCandidate candidate : candidates) {
            ProviderModelDescriptor descriptor = candidate.descriptor();
            Instant now = clock.now();
            if (!circuitBreaker.tryAcquire(descriptor.key(), now)) {
                continue;
            }
            GenerationRequest fitted = fittedRequest(request, descriptor);
            if (fitted == null) {
                continue;
            }
            AtomicBoolean firstTokenEmitted = new AtomicBoolean(false);
            Consumer<GenerationChunk> trackingConsumer = chunk -> {
                if (chunk != null && chunk.deltaText() != null && !chunk.deltaText().isEmpty()) {
                    firstTokenEmitted.set(true);
                }
                onChunk.accept(chunk);
            };
            recordAttempt(descriptor, now);
            try {
                ModelCompletionResult result = clientFor(descriptor)
                        .stream(fitted, trackingConsumer, cancelled);
                circuitBreaker.recordSuccess(descriptor.key());
                recordOutcome(descriptor, now, usageOrEstimate(result, fitted), true);
                return result.withProvider(descriptor.provider().slug(), result.modelId());
            } catch (ModelProviderException ex) {
                recordFailure(descriptor, now, ex);
                lastFailure = ex;
                // Depois do primeiro token o usuario ja viu texto deste
                // modelo: trocar de provedor duplicaria/misturaria a
                // resposta. Fallback so antes do primeiro token.
                if (firstTokenEmitted.get() || !isFallbackable(ex)) {
                    throw ex;
                }
            }
        }
        throw lastFailure != null ? lastFailure : noCandidate(request);
    }

    @Override
    public List<String> listAvailableModels() {
        return endpoints.stream()
                .flatMap(endpoint -> endpoint.models().stream())
                .map(ProviderModelDescriptor::modelId)
                .distinct()
                .toList();
    }

    @Override
    public List<ConfiguredProvider> configuredProviders() {
        return endpoints.stream()
                .map(endpoint -> new ConfiguredProvider(endpoint.provider(), endpoint.models()))
                .toList();
    }

    /**
     * Teste administrativo isolado: chama somente o provedor pedido, no
     * modelo de chat padrao dele (primeiro modelo sem visao do catalogo),
     * sem roteamento, sem fallback e sem respeitar circuit breaker aberto
     * (o admin quer justamente saber se ele voltou). O desfecho alimenta
     * circuit breaker e ledger como uma chamada normal. O resultado nao
     * carrega conteudo gerado, corpo do provedor nem chave.
     */
    @Override
    public ProviderTestResult testProvider(ProviderId provider) {
        ProviderEndpoint endpoint = endpoints.stream()
                .filter(candidate -> candidate.provider() == provider)
                .findFirst()
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND,
                        "Provedor nao configurado no servidor."));
        // Prefere modelo sem visao; provedor so com modelos multimodais
        // (Gemini) testa no primeiro deles, que tambem conversa.
        ProviderModelDescriptor descriptor = endpoint.models().stream()
                .filter(model -> !model.vision())
                .findFirst()
                .or(() -> endpoint.models().stream().findFirst())
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND,
                        "Provedor sem modelo de chat registrado no servidor."));
        GenerationRequest request = new GenerationRequest(
                descriptor.modelId(),
                List.of(new PromptMessage(ChatRole.USER, "Responda apenas: ok")),
                // Teto folgado: modelo com raciocinio gasta tokens pensando
                // antes de responder e um teto curto volta vazio.
                256, 0.0);
        Instant now = clock.now();
        recordAttempt(descriptor, now);
        long startedNanos = System.nanoTime();
        try {
            ModelCompletionResult result = endpoint.client().complete(request);
            long latencyMs = elapsedMs(startedNanos);
            circuitBreaker.recordSuccess(descriptor.key());
            recordOutcome(descriptor, now, usageOrEstimate(result, request), true);
            return ProviderTestResult.ok(provider, descriptor.modelId(), latencyMs);
        } catch (ModelProviderException ex) {
            long latencyMs = elapsedMs(startedNanos);
            recordFailure(descriptor, now, ex);
            return ProviderTestResult.error(provider, descriptor.modelId(), latencyMs, ex.failureKind());
        } catch (RuntimeException ex) {
            long latencyMs = elapsedMs(startedNanos);
            recordFailure(descriptor, now, new ModelProviderException(
                    ProviderFailureKind.BAD_RESPONSE, "Falha inesperada no teste do provedor."));
            return ProviderTestResult.error(provider, descriptor.modelId(), latencyMs,
                    ProviderFailureKind.BAD_RESPONSE);
        }
    }

    private static long elapsedMs(long startedNanos) {
        return Math.max(0L, (System.nanoTime() - startedNanos) / 1_000_000L);
    }

    /** Modelos registrados no pool (capacidades/privacidade/limites). */
    public List<ProviderModelDescriptor> registeredModels() {
        return endpoints.stream().flatMap(endpoint -> endpoint.models().stream()).toList();
    }

    private List<ProviderRouter.RoutedCandidate> route(GenerationRequest request) {
        Instant now = clock.now();
        Map<String, ProviderQuotaUsage> usage = readUsage(now);
        return ProviderRouter.route(request, registeredModels(), usage, circuitBreaker, now);
    }

    private GenerationRequest fittedRequest(GenerationRequest request, ProviderModelDescriptor descriptor) {
        return ContextBudgetPolicy.trimToFit(descriptor, request.messages(), request.maxTokens())
                .map(messages -> request.forCandidate(descriptor, messages))
                .orElse(null);
    }

    private ModelGatewayPort clientFor(ProviderModelDescriptor descriptor) {
        return endpoints.stream()
                .filter(endpoint -> endpoint.provider() == descriptor.provider())
                .findFirst()
                .map(ProviderEndpoint::client)
                .orElseThrow(() -> new ModelProviderException(
                        ProviderFailureKind.UNAVAILABLE, "Provedor nao configurado no servidor."));
    }

    private static boolean isFallbackable(ModelProviderException ex) {
        return switch (ex.failureKind()) {
            case RATE_LIMITED, TIMEOUT, UNAVAILABLE, UNAUTHORIZED, BAD_RESPONSE -> true;
            case CANCELLED -> false;
        };
    }

    private void recordFailure(ProviderModelDescriptor descriptor, Instant now, ModelProviderException ex) {
        if (ex.failureKind() != ProviderFailureKind.CANCELLED) {
            circuitBreaker.recordFailure(descriptor.key(), now);
        }
        recordOutcome(descriptor, now, TokenUsage.empty(), false);
    }

    private Map<String, ProviderQuotaUsage> readUsage(Instant now) {
        if (ledger == null) {
            return Map.of();
        }
        try {
            return ledger.usageForDay(LocalDate.ofInstant(now, ZoneOffset.UTC));
        } catch (RuntimeException ignored) {
            // Ledger indisponivel nao derruba o chat; cota volta a valer
            // quando ele responder (fail-open documentado no README).
            return Map.of();
        }
    }

    private void recordAttempt(ProviderModelDescriptor descriptor, Instant now) {
        if (ledger == null) {
            return;
        }
        try {
            ledger.recordAttempt(descriptor, LocalDate.ofInstant(now, ZoneOffset.UTC), now);
        } catch (RuntimeException ignored) {
            // Idem readUsage: telemetria de cota nunca quebra a geracao.
        }
    }

    private void recordOutcome(
            ProviderModelDescriptor descriptor, Instant now, TokenUsage usage, boolean success) {
        if (ledger == null) {
            return;
        }
        try {
            ledger.recordOutcome(descriptor, LocalDate.ofInstant(now, ZoneOffset.UTC), usage, success, now);
        } catch (RuntimeException ignored) {
            // Idem readUsage.
        }
    }

    private static TokenUsage usageOrEstimate(ModelCompletionResult result, GenerationRequest fitted) {
        TokenUsage usage = result.usage();
        if (usage != null && usage.totalTokens() > 0) {
            return usage;
        }
        int prompt = ContextBudgetPolicy.estimatePromptTokens(fitted.messages());
        int completion = TokenEstimator.estimateTokens(result.content());
        return new TokenUsage(prompt, completion, prompt + completion);
    }

    private ModelProviderException noCandidate(GenerationRequest request) {
        String message;
        if (request.hints().purpose() == RoutingPurpose.JUDGE) {
            message = "Juiz sem provedor gratuito fora do TryStac configurado; juiz desligado.";
        } else if (request.hints().requiresNoTraining()) {
            message = "Nenhum provedor que nao treina com os dados esta configurado no servidor "
                    + "para o modo Privado/projeto sensivel. Configure um provedor compativel no env "
                    + "do servidor ou use outra preferencia.";
        } else if (request.messages().stream().anyMatch(message2 -> message2.hasImages())) {
            message = "Nenhum modelo de visao disponivel no pool de provedores configurado.";
        } else {
            message = "Nenhum provedor de IA disponivel no momento (cota, circuit breaker ou contexto).";
        }
        return new ModelProviderException(ProviderFailureKind.UNAVAILABLE, message);
    }
}
