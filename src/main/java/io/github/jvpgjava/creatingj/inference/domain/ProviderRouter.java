package io.github.jvpgjava.creatingj.inference.domain;

import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.common.domain.EngineeringIntentRouter.EngineeringIntent;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Roteador do harness: filtra os candidatos do pool pelas regras duras
 * (visao, privacidade, juiz, cota do dia, circuit breaker, contexto) e
 * ordena os restantes por intencao/modo/dificuldade e pela preferencia
 * Auto/Rapido/Qualidade/Privado. O primeiro e tentado; os demais sao a
 * fila de fallback (so antes do primeiro token, ver harness).
 */
public final class ProviderRouter {

    private ProviderRouter() {
    }

    public record RoutedCandidate(ProviderModelDescriptor descriptor, double score, String reason) {
    }

    public static List<RoutedCandidate> route(
            GenerationRequest request,
            List<ProviderModelDescriptor> pool,
            Map<String, ProviderQuotaUsage> usageByKey,
            ProviderCircuitBreaker circuitBreaker,
            Instant now
    ) {
        RoutingHints hints = request.hints();
        boolean hasImages = request.messages().stream().anyMatch(PromptMessage::hasImages);
        Map<String, ProviderQuotaUsage> usage = usageByKey == null ? Map.of() : usageByKey;

        return pool.stream()
                .filter(descriptor -> eligible(descriptor, request, hints, hasImages, usage,
                        circuitBreaker, now))
                .map(descriptor -> new RoutedCandidate(
                        descriptor,
                        score(descriptor, hints, usage.get(descriptor.key())),
                        reason(descriptor, hints)))
                .sorted(Comparator.comparingDouble(RoutedCandidate::score).reversed()
                        .thenComparing(candidate -> candidate.descriptor().key()))
                .toList();
    }

    private static boolean eligible(
            ProviderModelDescriptor descriptor,
            GenerationRequest request,
            RoutingHints hints,
            boolean hasImages,
            Map<String, ProviderQuotaUsage> usage,
            ProviderCircuitBreaker circuitBreaker,
            Instant now
    ) {
        if (hasImages && !descriptor.vision()) {
            return false;
        }
        if (hints.requiresNoTraining() && !descriptor.safeForSensitive()) {
            return false;
        }
        if (hints.purpose() == RoutingPurpose.JUDGE) {
            // Juiz nunca roda no TryStac e so em faixa gratuita; sem
            // candidato assim, o juiz fica desligado (fail-open).
            if (descriptor.provider() == ProviderId.TRYSTAC || !descriptor.freeTier()) {
                return false;
            }
        }
        ProviderQuotaUsage used = usage.get(descriptor.key());
        if (used != null) {
            if (descriptor.dailyRequestLimit() > 0 && used.requests() >= descriptor.dailyRequestLimit()) {
                return false;
            }
            if (descriptor.dailyTokenLimit() > 0 && used.totalTokens() >= descriptor.dailyTokenLimit()) {
                return false;
            }
        }
        if (circuitBreaker != null && circuitBreaker.isOpen(descriptor.key(), now)) {
            return false;
        }
        return ContextBudgetPolicy.trimToFit(descriptor, request.messages(), request.maxTokens())
                .isPresent();
    }

    static double score(ProviderModelDescriptor descriptor, RoutingHints hints, ProviderQuotaUsage used) {
        double qualityWeight = qualityWeight(hints);
        double score = descriptor.qualityScore() * qualityWeight
                + descriptor.speedScore() * (1.0 - qualityWeight);

        if (hints.requestedModelId() != null && hints.requestedModelId().equals(descriptor.modelId())) {
            score += 1000.0;
        }
        if (hints.purpose() == RoutingPurpose.JUDGE && descriptor.freeTier()) {
            score += 5.0;
        }
        if (hints.preference() == RoutingPreference.FAST && descriptor.freeTier()) {
            score += 3.0;
        }
        if (hints.requiresNoTraining() && descriptor.safeForSensitive()) {
            score += 2.0;
        }
        score += intentBonus(descriptor, hints);
        score -= quotaPressurePenalty(descriptor, used);
        return score;
    }

    private static double qualityWeight(RoutingHints hints) {
        return switch (hints.preference()) {
            case FAST -> 0.25;
            case QUALITY -> 0.85;
            case PRIVATE -> 0.60;
            case AUTO -> autoQualityWeight(hints);
        };
    }

    private static double autoQualityWeight(RoutingHints hints) {
        if (hints.purpose() == RoutingPurpose.JUDGE) {
            return 0.45;
        }
        if (hints.purpose() == RoutingPurpose.AGENT || hints.difficulty() == TaskDifficulty.HIGH
                || hints.assistantMode() == AssistantMode.ARCHITECT) {
            return 0.78;
        }
        if (hints.difficulty() == TaskDifficulty.LOW || hints.assistantMode() == AssistantMode.EDU) {
            return 0.35;
        }
        return switch (hints.intent()) {
            case SECURITY_AND_AUTH, ARCHITECTURE_AND_REFACTOR, BUSINESS_RULE_AND_DOMAIN -> 0.72;
            case DEBUG_AND_FIX, DATABASE_AND_DATA, TESTING_AND_QA -> 0.62;
            case EDUCATION_AND_ONBOARDING -> 0.38;
            case GENERAL_ENGINEERING -> 0.55;
        };
    }

    private static double intentBonus(ProviderModelDescriptor descriptor, RoutingHints hints) {
        return switch (hints.intent()) {
            case SECURITY_AND_AUTH, ARCHITECTURE_AND_REFACTOR ->
                    descriptor.qualityScore() >= 85 ? 4.0 : 0.0;
            case EDUCATION_AND_ONBOARDING -> descriptor.speedScore() >= 85 ? 3.0 : 0.0;
            default -> 0.0;
        };
    }

    /** Perto do teto diario conhecido, o candidato perde prioridade. */
    private static double quotaPressurePenalty(ProviderModelDescriptor descriptor, ProviderQuotaUsage used) {
        if (used == null) {
            return 0.0;
        }
        double penalty = 0.0;
        if (descriptor.dailyRequestLimit() > 0) {
            double ratio = (double) used.requests() / descriptor.dailyRequestLimit();
            if (ratio > 0.9) {
                penalty += 15.0;
            } else if (ratio > 0.75) {
                penalty += 6.0;
            }
        }
        if (descriptor.dailyTokenLimit() > 0) {
            double ratio = (double) used.totalTokens() / descriptor.dailyTokenLimit();
            if (ratio > 0.9) {
                penalty += 15.0;
            } else if (ratio > 0.75) {
                penalty += 6.0;
            }
        }
        return penalty;
    }

    private static String reason(ProviderModelDescriptor descriptor, RoutingHints hints) {
        if (hints.requestedModelId() != null && hints.requestedModelId().equals(descriptor.modelId())) {
            return "modelo solicitado";
        }
        return switch (hints.preference()) {
            case FAST -> "preferencia rapido";
            case QUALITY -> "preferencia qualidade";
            case PRIVATE -> "preferencia privado (sem treino)";
            case AUTO -> hints.sensitiveProject()
                    ? "projeto sensivel (sem treino)"
                    : "auto por intencao/modo/dificuldade";
        };
    }

    /** Dificuldade estimada a partir de intencao, modo e tamanho do pedido. */
    public static TaskDifficulty estimateDifficulty(
            EngineeringIntent intent,
            AssistantMode mode,
            int promptChars,
            boolean hasImages
    ) {
        if (mode == AssistantMode.ARCHITECT
                || intent == EngineeringIntent.ARCHITECTURE_AND_REFACTOR
                || intent == EngineeringIntent.SECURITY_AND_AUTH
                || promptChars > 24_000) {
            return TaskDifficulty.HIGH;
        }
        if (mode == AssistantMode.EDU
                || intent == EngineeringIntent.EDUCATION_AND_ONBOARDING
                || (promptChars > 0 && promptChars < 2_000 && !hasImages
                        && intent == EngineeringIntent.GENERAL_ENGINEERING)) {
            return TaskDifficulty.LOW;
        }
        return TaskDifficulty.MEDIUM;
    }
}
