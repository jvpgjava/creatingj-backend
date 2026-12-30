package io.github.jvpgjava.creatingj.inference.harness;

import io.github.jvpgjava.creatingj.common.domain.GuardrailJudgePolicy.JudgeVerdict;
import io.github.jvpgjava.creatingj.conversation.adapter.out.guard.ModelGatewayGuardrailJudgeAdapter;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.inference.adapter.out.persistence.InMemoryProviderQuotaLedgerAdapter;
import io.github.jvpgjava.creatingj.inference.adapter.out.provider.HarnessModelGatewayAdapter;
import io.github.jvpgjava.creatingj.inference.adapter.out.provider.ProviderEndpoint;
import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.inference.domain.GenerationChunk;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.ModelCompletionResult;
import io.github.jvpgjava.creatingj.inference.domain.PrivacyClass;
import io.github.jvpgjava.creatingj.inference.domain.ProviderCircuitBreaker;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;
import io.github.jvpgjava.creatingj.project.application.port.out.ProjectStorePort;
import io.github.jvpgjava.creatingj.project.application.usecase.LoadProjectSensitivityInteractor;
import io.github.jvpgjava.creatingj.project.domain.Project;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

class SensitiveProjectAndJudgeTest {

    private static final Instant NOW = Instant.parse("2026-12-29T12:00:00Z");
    private static final String TRIGGER_RESPONSE =
            "Garanto 100% que executei localmente e passou em todos os testes.";

    private static ModelGatewayPort recording(AtomicInteger calls, AtomicReference<String> model) {
        return new ModelGatewayPort() {
            @Override
            public ModelCompletionResult complete(GenerationRequest request) {
                calls.incrementAndGet();
                model.set(request.modelId());
                return new ModelCompletionResult(
                        "{\"violation\":false,\"reason\":\"\",\"advisory\":\"\"}",
                        request.modelId(), "stop", new TokenUsage(5, 5, 10));
            }

            @Override
            public ModelCompletionResult stream(GenerationRequest request,
                    Consumer<GenerationChunk> onChunk, BooleanSupplier cancelled) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<String> listAvailableModels() {
                return List.of();
            }
        };
    }

    private static HarnessModelGatewayAdapter harness(List<ProviderEndpoint> endpoints) {
        return new HarnessModelGatewayAdapter(endpoints, new InMemoryProviderQuotaLedgerAdapter(),
                new ProviderCircuitBreaker(3, Duration.ofSeconds(60)), () -> NOW);
    }

    @Test
    void judgeStaysOffWhenOnlyTryStacIsConfigured() {
        var trystacCalls = new AtomicInteger();
        var judge = new ModelGatewayGuardrailJudgeAdapter(harness(List.of(
                new ProviderEndpoint(ProviderId.TRYSTAC,
                        recording(trystacCalls, new AtomicReference<>()),
                        List.of(ProviderModelDescriptor.builder(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash")
                                .freeTier(true).build())))),
                true, "");

        JudgeVerdict verdict = judge.evaluate(
                "z-ai/glm-5.3-flash", "pergunta", TRIGGER_RESPONSE, "", false);

        assertThat(verdict.violation()).isFalse();
        assertThat(trystacCalls.get()).isZero();
    }

    @Test
    void judgeUsesFreeProviderOutsideTryStac() {
        var trystacCalls = new AtomicInteger();
        var groqCalls = new AtomicInteger();
        var groqModel = new AtomicReference<String>();
        var judge = new ModelGatewayGuardrailJudgeAdapter(harness(List.of(
                new ProviderEndpoint(ProviderId.TRYSTAC,
                        recording(trystacCalls, new AtomicReference<>()),
                        List.of(ProviderModelDescriptor.builder(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash")
                                .qualityScore(99).speedScore(99).freeTier(true).build())),
                new ProviderEndpoint(ProviderId.GROQ,
                        recording(groqCalls, groqModel),
                        List.of(ProviderModelDescriptor.builder(ProviderId.GROQ, "llama-3.1-8b-instant")
                                .freeTier(true).privacy(PrivacyClass.NO_TRAINING).build())))),
                true, "");

        JudgeVerdict verdict = judge.evaluate(
                "z-ai/glm-5.3-flash", "pergunta", TRIGGER_RESPONSE, "", false, true);

        assertThat(verdict.violation()).isFalse();
        assertThat(trystacCalls.get()).isZero();
        assertThat(groqCalls.get()).isEqualTo(1);
        assertThat(groqModel.get()).isEqualTo("llama-3.1-8b-instant");
    }

    @Test
    void sensitiveFlagIsLoadedOnlyForTheOwner() {
        UserId owner = new UserId(UUID.randomUUID());
        UserId other = new UserId(UUID.randomUUID());
        Project project = Project.create(
                ProjectId.random(), owner, "Segredo", "segredo", "", true, NOW);
        ProjectStorePort store = new ProjectStorePort() {
            @Override public Project save(Project p) { return p; }
            @Override public Optional<Project> findById(ProjectId id) {
                return project.id().equals(id) ? Optional.of(project) : Optional.empty();
            }
            @Override public Optional<Project> findByOwnerAndSlug(UserId o, String slug) {
                return Optional.empty();
            }
            @Override public List<Project> findByOwner(UserId o, int offset, int limit) {
                return List.of();
            }
            @Override public long countByOwner(UserId o) { return 0; }
            @Override public void deleteById(ProjectId id) { }
        };
        var sensitivity = new LoadProjectSensitivityInteractor(store);

        assertThat(project.sensitive()).isTrue();
        assertThat(sensitivity.isSensitive(owner, project.id())).isTrue();
        assertThat(sensitivity.isSensitive(other, project.id())).isFalse();
        assertThat(sensitivity.isSensitive(owner, null)).isFalse();
    }
}
