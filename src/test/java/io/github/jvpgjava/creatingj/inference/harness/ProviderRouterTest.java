package io.github.jvpgjava.creatingj.inference.harness;

import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.common.domain.EngineeringIntentRouter.EngineeringIntent;
import io.github.jvpgjava.creatingj.inference.domain.ChatRole;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.PrivacyClass;
import io.github.jvpgjava.creatingj.inference.domain.PromptImage;
import io.github.jvpgjava.creatingj.inference.domain.PromptMessage;
import io.github.jvpgjava.creatingj.inference.domain.ProviderCircuitBreaker;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;
import io.github.jvpgjava.creatingj.inference.domain.ProviderQuotaUsage;
import io.github.jvpgjava.creatingj.inference.domain.ProviderRouter;
import io.github.jvpgjava.creatingj.inference.domain.RoutingHints;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPreference;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPurpose;
import io.github.jvpgjava.creatingj.inference.domain.TaskDifficulty;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderRouterTest {

    private static final Instant NOW = Instant.parse("2026-12-29T12:00:00Z");

    private static ProviderModelDescriptor model(
            ProviderId provider, String modelId, int quality, int speed) {
        return ProviderModelDescriptor.builder(provider, modelId)
                .qualityScore(quality).speedScore(speed).build();
    }

    private static GenerationRequest request(RoutingHints hints) {
        return new GenerationRequest("padrao",
                List.of(new PromptMessage(ChatRole.USER, "Explique o bug")), 512, 0.2, hints);
    }

    private static RoutingHints hints(RoutingPreference preference) {
        return new RoutingHints(preference, RoutingPurpose.CHAT, AssistantMode.DEFAULT,
                EngineeringIntent.GENERAL_ENGINEERING, TaskDifficulty.MEDIUM, false, null);
    }

    private static List<String> keys(List<ProviderRouter.RoutedCandidate> candidates) {
        return candidates.stream().map(c -> c.descriptor().key()).toList();
    }

    @Test
    void fastPreferencePicksFastestAndQualityPicksBest() {
        var pool = List.of(
                model(ProviderId.GROQ, "rapido", 55, 99),
                model(ProviderId.GEMINI, "forte", 92, 50),
                model(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash", 78, 88));

        assertThat(keys(ProviderRouter.route(request(hints(RoutingPreference.FAST)),
                pool, Map.of(), new ProviderCircuitBreaker(), NOW)).get(0))
                .isEqualTo("groq:rapido");
        assertThat(keys(ProviderRouter.route(request(hints(RoutingPreference.QUALITY)),
                pool, Map.of(), new ProviderCircuitBreaker(), NOW)).get(0))
                .isEqualTo("gemini:forte");
    }

    @Test
    void autoWeighsDifficultyAndMode() {
        var pool = List.of(
                model(ProviderId.GROQ, "rapido", 55, 99),
                model(ProviderId.GEMINI, "forte", 92, 50));

        var hard = new RoutingHints(RoutingPreference.AUTO, RoutingPurpose.CHAT,
                AssistantMode.ARCHITECT, EngineeringIntent.ARCHITECTURE_AND_REFACTOR,
                TaskDifficulty.HIGH, false, null);
        var easy = new RoutingHints(RoutingPreference.AUTO, RoutingPurpose.CHAT,
                AssistantMode.EDU, EngineeringIntent.EDUCATION_AND_ONBOARDING,
                TaskDifficulty.LOW, false, null);

        assertThat(keys(ProviderRouter.route(request(hard), pool, Map.of(),
                new ProviderCircuitBreaker(), NOW)).get(0)).isEqualTo("gemini:forte");
        assertThat(keys(ProviderRouter.route(request(easy), pool, Map.of(),
                new ProviderCircuitBreaker(), NOW)).get(0)).isEqualTo("groq:rapido");
    }

    @Test
    void privateAndSensitiveOnlyAllowNoTrainingProviders() {
        var pool = List.of(
                ProviderModelDescriptor.builder(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash")
                        .qualityScore(99).speedScore(99).privacy(PrivacyClass.UNKNOWN).build(),
                ProviderModelDescriptor.builder(ProviderId.DEEPSEEK, "deepseek-chat")
                        .qualityScore(95).speedScore(95).privacy(PrivacyClass.MAY_TRAIN).build(),
                ProviderModelDescriptor.builder(ProviderId.GROQ, "llama")
                        .qualityScore(70).speedScore(90).privacy(PrivacyClass.NO_TRAINING).build());

        assertThat(keys(ProviderRouter.route(request(hints(RoutingPreference.PRIVATE)),
                pool, Map.of(), new ProviderCircuitBreaker(), NOW)))
                .containsExactly("groq:llama");

        var sensitive = hints(RoutingPreference.AUTO).withSensitiveProject(true);
        assertThat(keys(ProviderRouter.route(request(sensitive),
                pool, Map.of(), new ProviderCircuitBreaker(), NOW)))
                .containsExactly("groq:llama");
    }

    @Test
    void judgeNeverUsesTryStacAndOnlyFreeTier() {
        var pool = List.of(
                ProviderModelDescriptor.builder(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash")
                        .qualityScore(99).speedScore(99).freeTier(true).build(),
                ProviderModelDescriptor.builder(ProviderId.DEEPSEEK, "deepseek-chat")
                        .qualityScore(90).speedScore(90).freeTier(false).build(),
                ProviderModelDescriptor.builder(ProviderId.GROQ, "llama")
                        .qualityScore(70).speedScore(90).freeTier(true).build());
        var judge = hints(RoutingPreference.AUTO).withPurpose(RoutingPurpose.JUDGE);

        assertThat(keys(ProviderRouter.route(request(judge), pool, Map.of(),
                new ProviderCircuitBreaker(), NOW))).containsExactly("groq:llama");

        // So TryStac configurado: nenhum candidato, juiz desligado.
        assertThat(ProviderRouter.route(request(judge), List.of(pool.get(0)), Map.of(),
                new ProviderCircuitBreaker(), NOW)).isEmpty();
    }

    @Test
    void visionRequestOnlyRoutesToVisionModels() {
        String png = Base64.getEncoder().encodeToString(new byte[]{1, 2, 3});
        var imageRequest = new GenerationRequest("padrao",
                List.of(new PromptMessage(ChatRole.USER, "O que e isso?",
                        List.of(new PromptImage("image/png", png)))),
                512, 0.2, hints(RoutingPreference.AUTO));
        var pool = List.of(
                model(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash", 99, 99),
                ProviderModelDescriptor.builder(ProviderId.TRYSTAC, "qwen/qwen3.5-9b")
                        .vision(true).qualityScore(62).speedScore(80).build());

        assertThat(keys(ProviderRouter.route(imageRequest, pool, Map.of(),
                new ProviderCircuitBreaker(), NOW)))
                .containsExactly("trystac:qwen/qwen3.5-9b");
    }

    @Test
    void exhaustedDailyQuotaAndOpenCircuitRemoveCandidate() {
        var limited = ProviderModelDescriptor.builder(ProviderId.GROQ, "llama")
                .qualityScore(99).speedScore(99).dailyRequestLimit(10).build();
        var backup = model(ProviderId.TRYSTAC, "z-ai/glm-5.3-flash", 70, 80);
        var usage = Map.of(limited.key(), new ProviderQuotaUsage(
                ProviderId.GROQ, "llama", LocalDate.of(2026, 12, 29), 10, 0, 0, 0));

        assertThat(keys(ProviderRouter.route(request(hints(RoutingPreference.AUTO)),
                List.of(limited, backup), usage, new ProviderCircuitBreaker(), NOW)))
                .containsExactly("trystac:z-ai/glm-5.3-flash");

        var breaker = new ProviderCircuitBreaker(2, java.time.Duration.ofSeconds(60));
        breaker.recordFailure(backup.key(), NOW);
        breaker.recordFailure(backup.key(), NOW);
        assertThat(keys(ProviderRouter.route(request(hints(RoutingPreference.AUTO)),
                List.of(backup), Map.of(), breaker, NOW))).isEmpty();
        // Depois do cooldown a prova half-open volta a ser elegivel.
        assertThat(keys(ProviderRouter.route(request(hints(RoutingPreference.AUTO)),
                List.of(backup), Map.of(), breaker, NOW.plusSeconds(61)))).hasSize(1);
    }

    @Test
    void requestedModelWinsButPrivacyFilterStillApplies() {
        var pool = List.of(
                ProviderModelDescriptor.builder(ProviderId.DEEPSEEK, "deepseek-chat")
                        .qualityScore(50).speedScore(50).privacy(PrivacyClass.MAY_TRAIN).build(),
                ProviderModelDescriptor.builder(ProviderId.GROQ, "llama")
                        .qualityScore(99).speedScore(99).privacy(PrivacyClass.NO_TRAINING).build());

        var requested = hints(RoutingPreference.AUTO).withRequestedModelId("deepseek-chat");
        assertThat(keys(ProviderRouter.route(request(requested), pool, Map.of(),
                new ProviderCircuitBreaker(), NOW)).get(0)).isEqualTo("deepseek:deepseek-chat");

        var requestedPrivate = hints(RoutingPreference.PRIVATE).withRequestedModelId("deepseek-chat");
        assertThat(keys(ProviderRouter.route(request(requestedPrivate), pool, Map.of(),
                new ProviderCircuitBreaker(), NOW))).containsExactly("groq:llama");
    }

    @Test
    void difficultyEstimationFollowsIntentModeAndSize() {
        assertThat(ProviderRouter.estimateDifficulty(
                EngineeringIntent.ARCHITECTURE_AND_REFACTOR, AssistantMode.DEFAULT, 100, false))
                .isEqualTo(TaskDifficulty.HIGH);
        assertThat(ProviderRouter.estimateDifficulty(
                EngineeringIntent.GENERAL_ENGINEERING, AssistantMode.EDU, 100, false))
                .isEqualTo(TaskDifficulty.LOW);
        assertThat(ProviderRouter.estimateDifficulty(
                EngineeringIntent.DEBUG_AND_FIX, AssistantMode.DEFAULT, 5_000, false))
                .isEqualTo(TaskDifficulty.MEDIUM);
        assertThat(RoutingPreference.parseOrDefault("Privado")).isEqualTo(RoutingPreference.PRIVATE);
        assertThat(RoutingPreference.parseOrDefault("rapido")).isEqualTo(RoutingPreference.FAST);
        assertThat(RoutingPreference.parseOrDefault("qualidade")).isEqualTo(RoutingPreference.QUALITY);
        assertThat(RoutingPreference.parseOrDefault(null)).isEqualTo(RoutingPreference.AUTO);
    }
}
