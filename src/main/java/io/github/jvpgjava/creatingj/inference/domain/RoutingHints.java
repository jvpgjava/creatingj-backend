package io.github.jvpgjava.creatingj.inference.domain;

import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.common.domain.EngineeringIntentRouter.EngineeringIntent;

/**
 * Sinais que o roteador do harness usa para ordenar os candidatos:
 * preferencia do usuario (Auto/Rapido/Qualidade/Privado), finalidade,
 * modo do assistente, intencao de engenharia, dificuldade estimada,
 * projeto sensivel e modelo explicitamente pedido (quando houver).
 */
public record RoutingHints(
        RoutingPreference preference,
        RoutingPurpose purpose,
        AssistantMode assistantMode,
        EngineeringIntent intent,
        TaskDifficulty difficulty,
        boolean sensitiveProject,
        String requestedModelId
) {

    public RoutingHints {
        preference = preference == null ? RoutingPreference.AUTO : preference;
        purpose = purpose == null ? RoutingPurpose.CHAT : purpose;
        assistantMode = assistantMode == null ? AssistantMode.DEFAULT : assistantMode;
        intent = intent == null ? EngineeringIntent.GENERAL_ENGINEERING : intent;
        difficulty = difficulty == null ? TaskDifficulty.MEDIUM : difficulty;
        requestedModelId = requestedModelId == null || requestedModelId.isBlank()
                ? null : requestedModelId.trim();
    }

    public static RoutingHints defaults() {
        return new RoutingHints(RoutingPreference.AUTO, RoutingPurpose.CHAT, AssistantMode.DEFAULT,
                EngineeringIntent.GENERAL_ENGINEERING, TaskDifficulty.MEDIUM, false, null);
    }

    /** Privado ou projeto sensivel: so provedor que nao treina com os dados. */
    public boolean requiresNoTraining() {
        return preference == RoutingPreference.PRIVATE || sensitiveProject;
    }

    public RoutingHints withPreference(RoutingPreference value) {
        return new RoutingHints(value, purpose, assistantMode, intent, difficulty, sensitiveProject,
                requestedModelId);
    }

    public RoutingHints withPurpose(RoutingPurpose value) {
        return new RoutingHints(preference, value, assistantMode, intent, difficulty, sensitiveProject,
                requestedModelId);
    }

    public RoutingHints withSensitiveProject(boolean value) {
        return new RoutingHints(preference, purpose, assistantMode, intent, difficulty, value,
                requestedModelId);
    }

    public RoutingHints withRequestedModelId(String value) {
        return new RoutingHints(preference, purpose, assistantMode, intent, difficulty, sensitiveProject,
                value);
    }
}
