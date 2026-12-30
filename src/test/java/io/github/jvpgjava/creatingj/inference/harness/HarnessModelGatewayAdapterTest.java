package io.github.jvpgjava.creatingj.inference.harness;

import io.github.jvpgjava.creatingj.inference.adapter.out.persistence.InMemoryProviderQuotaLedgerAdapter;
import io.github.jvpgjava.creatingj.inference.adapter.out.provider.HarnessModelGatewayAdapter;
import io.github.jvpgjava.creatingj.inference.adapter.out.provider.ProviderEndpoint;
import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.inference.domain.ChatRole;
import io.github.jvpgjava.creatingj.inference.domain.GenerationChunk;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.ModelCompletionResult;
import io.github.jvpgjava.creatingj.inference.domain.ModelProviderException;
import io.github.jvpgjava.creatingj.inference.domain.PrivacyClass;
import io.github.jvpgjava.creatingj.inference.domain.PromptMessage;
import io.github.jvpgjava.creatingj.inference.domain.ProviderCircuitBreaker;
import io.github.jvpgjava.creatingj.inference.domain.ProviderFailureKind;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;
import io.github.jvpgjava.creatingj.inference.domain.RoutingHints;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPreference;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPurpose;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HarnessModelGatewayAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-29T12:00:00Z");

    private static ProviderModelDescriptor descriptor(ProviderId provider, String model, int quality) {
        return ProviderModelDescriptor.builder(provider, model)
                .qualityScore(quality).speedScore(quality).build();
    }

    private static ModelGatewayPort failing(ProviderFailureKind kind, AtomicInteger calls) {
        return new ModelGatewayPort() {
            @Override
            public ModelCompletionResult complete(GenerationRequest request) {
                calls.incrementAndGet();
                throw new ModelProviderException(kind, "falha simulada");
            }

            @Override
            public ModelCompletionResult stream(GenerationRequest request,
                    Consumer<GenerationChunk> onChunk, BooleanSupplier cancelled) {
                calls.incrementAndGet();
                throw new ModelProviderException(kind, "falha simulada");
            }

            @Override
            public List<String> listAvailableModels() {
                return List.of();
            }
        };
    }

    private static ModelGatewayPort succeeding(String content, AtomicInteger calls) {
        return new ModelGatewayPort() {
            @Override
            public ModelCompletionResult complete(GenerationRequest request) {
                calls.incrementAndGet();
                return new ModelCompletionResult(content, request.modelId(), "stop",
                        new TokenUsage(10, 5, 15));
            }

            @Override
            public ModelCompletionResult stream(GenerationRequest request,
                    Consumer<GenerationChunk> onChunk, BooleanSupplier cancelled) {
                calls.incrementAndGet();
                onChunk.accept(new GenerationChunk(content, null, null));
                return new ModelCompletionResult(content, request.modelId(), "stop",
                        new TokenUsage(10, 5, 15));
            }

            @Override
            public List<String> listAvailableModels() {
                return List.of();
            }
        };
    }

    private static GenerationRequest request() {
        return new GenerationRequest("padrao",
                List.of(new PromptMessage(ChatRole.USER, "Oi")), 512, 0.2);
    }

    private HarnessModelGatewayAdapter harness(
            List<ProviderEndpoint> endpoints, InMemoryProviderQuotaLedgerAdapter ledger) {
        return new HarnessModelGatewayAdapter(endpoints, ledger,
                new ProviderCircuitBreaker(3, Duration.ofSeconds(60)), () -> NOW);
    }

    @Test
    void completeFallsBackToNextProviderAndReportsActualModelAndProvider() {
        var firstCalls = new AtomicInteger();
        var secondCalls = new AtomicInteger();
        var ledger = new InMemoryProviderQuotaLedgerAdapter();
        var harness = harness(List.of(
                new ProviderEndpoint(ProviderId.GEMINI,
                        failing(ProviderFailureKind.RATE_LIMITED, firstCalls),
                        List.of(descriptor(ProviderId.GEMINI, "gemini-2.5-pro", 95))),
                new ProviderEndpoint(ProviderId.TRYSTAC,
                        succeeding("resposta", secondCalls),
                        List.of(descriptor(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash", 70)))),
                ledger);

        ModelCompletionResult result = harness.complete(request());

        assertThat(result.content()).isEqualTo("resposta");
        assertThat(result.modelId()).isEqualTo("z-ai/glm-5.3-flash");
        assertThat(result.providerId()).isEqualTo("trystac");
        assertThat(firstCalls.get()).isEqualTo(1);
        assertThat(secondCalls.get()).isEqualTo(1);

        var usage = ledger.usageForDay(LocalDate.of(2026, 12, 29));
        assertThat(usage.get("gemini:gemini-2.5-pro").requests()).isEqualTo(1);
        assertThat(usage.get("gemini:gemini-2.5-pro").failures()).isEqualTo(1);
        assertThat(usage.get("trystac:z-ai/glm-5.3-flash").totalTokens()).isEqualTo(15);
    }

    @Test
    void streamFallsBackOnlyBeforeFirstToken() {
        var secondCalls = new AtomicInteger();
        var ledger = new InMemoryProviderQuotaLedgerAdapter();
        var harness = harness(List.of(
                new ProviderEndpoint(ProviderId.GEMINI,
                        failing(ProviderFailureKind.UNAVAILABLE, new AtomicInteger()),
                        List.of(descriptor(ProviderId.GEMINI, "gemini-2.5-pro", 95))),
                new ProviderEndpoint(ProviderId.TRYSTAC,
                        succeeding("ola", secondCalls),
                        List.of(descriptor(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash", 70)))),
                ledger);

        List<String> deltas = new ArrayList<>();
        ModelCompletionResult result = harness.stream(request(),
                chunk -> deltas.add(chunk.deltaText()), () -> false);

        assertThat(deltas).containsExactly("ola");
        assertThat(result.providerId()).isEqualTo("trystac");
        assertThat(secondCalls.get()).isEqualTo(1);
    }

    @Test
    void streamDoesNotFallBackAfterFirstToken() {
        var secondCalls = new AtomicInteger();
        ModelGatewayPort emitsThenFails = new ModelGatewayPort() {
            @Override
            public ModelCompletionResult complete(GenerationRequest request) {
                throw new UnsupportedOperationException();
            }

            @Override
            public ModelCompletionResult stream(GenerationRequest request,
                    Consumer<GenerationChunk> onChunk, BooleanSupplier cancelled) {
                onChunk.accept(new GenerationChunk("parte ", null, null));
                throw new ModelProviderException(ProviderFailureKind.UNAVAILABLE, "caiu no meio");
            }

            @Override
            public List<String> listAvailableModels() {
                return List.of();
            }
        };
        var harness = harness(List.of(
                new ProviderEndpoint(ProviderId.GEMINI, emitsThenFails,
                        List.of(descriptor(ProviderId.GEMINI, "gemini-2.5-pro", 95))),
                new ProviderEndpoint(ProviderId.TRYSTAC,
                        succeeding("nao deveria vir", secondCalls),
                        List.of(descriptor(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash", 70)))),
                new InMemoryProviderQuotaLedgerAdapter());

        List<String> deltas = new ArrayList<>();
        assertThatThrownBy(() -> harness.stream(request(),
                chunk -> deltas.add(chunk.deltaText()), () -> false))
                .isInstanceOf(ModelProviderException.class);
        assertThat(deltas).containsExactly("parte ");
        assertThat(secondCalls.get()).isZero();
    }

    @Test
    void cancelledNeverFallsBack() {
        var secondCalls = new AtomicInteger();
        var harness = harness(List.of(
                new ProviderEndpoint(ProviderId.GEMINI,
                        failing(ProviderFailureKind.CANCELLED, new AtomicInteger()),
                        List.of(descriptor(ProviderId.GEMINI, "gemini-2.5-pro", 95))),
                new ProviderEndpoint(ProviderId.TRYSTAC,
                        succeeding("x", secondCalls),
                        List.of(descriptor(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash", 70)))),
                new InMemoryProviderQuotaLedgerAdapter());

        assertThatThrownBy(() -> harness.complete(request()))
                .isInstanceOf(ModelProviderException.class)
                .satisfies(ex -> assertThat(((ModelProviderException) ex).failureKind())
                        .isEqualTo(ProviderFailureKind.CANCELLED));
        assertThat(secondCalls.get()).isZero();
    }

    @Test
    void judgeWithOnlyTryStacHasNoCandidate() {
        var calls = new AtomicInteger();
        var harness = harness(List.of(
                new ProviderEndpoint(ProviderId.TRYSTAC, succeeding("x", calls),
                        List.of(ProviderModelDescriptor.builder(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash")
                                .freeTier(true).build()))),
                new InMemoryProviderQuotaLedgerAdapter());
        var judgeRequest = new GenerationRequest("judge-auto",
                List.of(new PromptMessage(ChatRole.USER, "avalie")), 180, 0.0,
                RoutingHints.defaults().withPurpose(RoutingPurpose.JUDGE));

        assertThatThrownBy(() -> harness.complete(judgeRequest))
                .isInstanceOf(ModelProviderException.class)
                .hasMessageContaining("Juiz sem provedor gratuito");
        assertThat(calls.get()).isZero();
    }

    @Test
    void privateWithoutNoTrainingProviderFailsWithClearMessage() {
        var calls = new AtomicInteger();
        var harness = harness(List.of(
                new ProviderEndpoint(ProviderId.TRYSTAC, succeeding("x", calls),
                        List.of(descriptor(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash", 70)))),
                new InMemoryProviderQuotaLedgerAdapter());
        var privateRequest = new GenerationRequest("padrao",
                List.of(new PromptMessage(ChatRole.USER, "segredo")), 512, 0.2,
                RoutingHints.defaults().withPreference(RoutingPreference.PRIVATE));

        assertThatThrownBy(() -> harness.complete(privateRequest))
                .isInstanceOf(ModelProviderException.class)
                .hasMessageContaining("nao treina com os dados");
        assertThat(calls.get()).isZero();
    }

    @Test
    void circuitBreakerSkipsFailingProviderAfterThreshold() {
        var firstCalls = new AtomicInteger();
        var secondCalls = new AtomicInteger();
        var harness = new HarnessModelGatewayAdapter(List.of(
                new ProviderEndpoint(ProviderId.GEMINI,
                        failing(ProviderFailureKind.UNAVAILABLE, firstCalls),
                        List.of(descriptor(ProviderId.GEMINI, "gemini-2.5-pro", 95))),
                new ProviderEndpoint(ProviderId.GROQ, succeeding("ok", secondCalls),
                        List.of(ProviderModelDescriptor.builder(ProviderId.GROQ, "llama")
                                .qualityScore(70).speedScore(90)
                                .privacy(PrivacyClass.NO_TRAINING).build()))),
                new InMemoryProviderQuotaLedgerAdapter(),
                new ProviderCircuitBreaker(2, Duration.ofSeconds(60)),
                () -> NOW);

        harness.complete(request());
        harness.complete(request());
        harness.complete(request());

        // Abriu apos 2 falhas: a 3a chamada nem tenta o Gemini.
        assertThat(firstCalls.get()).isEqualTo(2);
        assertThat(secondCalls.get()).isEqualTo(3);
    }

    @Test
    void worksWithOnlyTryStacConfigured() {
        var calls = new AtomicInteger();
        var harness = harness(List.of(
                new ProviderEndpoint(ProviderId.TRYSTAC, succeeding("so trystac", calls),
                        List.of(descriptor(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash", 78),
                                ProviderModelDescriptor.builder(ProviderId.TRYSTAC, "qwen/qwen3.5-9b")
                                        .vision(true).qualityScore(62).speedScore(80).build()))),
                new InMemoryProviderQuotaLedgerAdapter());

        assertThat(harness.complete(request()).providerId()).isEqualTo("trystac");
        assertThat(harness.listAvailableModels())
                .containsExactly("z-ai/glm-5.3-flash", "qwen/qwen3.5-9b");
    }
}
