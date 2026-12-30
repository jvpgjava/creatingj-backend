package io.github.jvpgjava.creatingj.conversation.adapter.out.guard;

import io.github.jvpgjava.creatingj.common.domain.GuardrailJudgePolicy;
import io.github.jvpgjava.creatingj.common.domain.GuardrailJudgePolicy.JudgeVerdict;
import io.github.jvpgjava.creatingj.conversation.application.port.out.GuardrailJudgePort;
import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.inference.domain.ChatRole;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.ModelCompletionResult;
import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.common.domain.EngineeringIntentRouter.EngineeringIntent;
import io.github.jvpgjava.creatingj.inference.domain.PromptMessage;
import io.github.jvpgjava.creatingj.inference.domain.RoutingHints;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPreference;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPurpose;
import io.github.jvpgjava.creatingj.inference.domain.TaskDifficulty;

import java.util.List;

public final class ModelGatewayGuardrailJudgeAdapter implements GuardrailJudgePort {

    private static final int JUDGE_MAX_TOKENS = 180;
    private static final double JUDGE_TEMPERATURE = 0.0;

    private final ModelGatewayPort modelGateway;
    private final boolean enabled;
    private final String dedicatedJudgeModel;

    public ModelGatewayGuardrailJudgeAdapter(
            ModelGatewayPort modelGateway,
            boolean enabled,
            String dedicatedJudgeModel
    ) {
        this.modelGateway = modelGateway;
        this.enabled = enabled;
        this.dedicatedJudgeModel = dedicatedJudgeModel == null ? "" : dedicatedJudgeModel.trim();
    }

    @Override
    public JudgeVerdict evaluate(
            String fallbackModelId,
            String userQuestion,
            String candidateResponse,
            String projectRulesContext,
            boolean hasOfficialDocs
    ) {
        return evaluate(fallbackModelId, userQuestion, candidateResponse, projectRulesContext,
                hasOfficialDocs, false);
    }

    @Override
    public JudgeVerdict evaluate(
            String fallbackModelId,
            String userQuestion,
            String candidateResponse,
            String projectRulesContext,
            boolean hasOfficialDocs,
            boolean sensitiveProject
    ) {
        if (!enabled || modelGateway == null) {
            return JudgeVerdict.APPROVED;
        }
        boolean hasRules = projectRulesContext != null && !projectRulesContext.isBlank();
        if (!GuardrailJudgePolicy.shouldInvokeJudge(candidateResponse, hasRules, hasOfficialDocs)) {
            return JudgeVerdict.APPROVED;
        }
        // Juiz nunca roda no TryStac: o harness so aceita provedor com
        // faixa gratuita fora dele; sem candidato, lanca e o fail-open
        // abaixo mantem o juiz desligado. O modelo da conversa nao e
        // fallback do juiz, so o modelo dedicado opcional vira pedido.
        String requestedModelId = dedicatedJudgeModel.isBlank() ? null : dedicatedJudgeModel;
        String modelId = requestedModelId == null ? "judge-auto" : requestedModelId;
        try {
            List<PromptMessage> messages = List.of(
                    new PromptMessage(ChatRole.SYSTEM, GuardrailJudgePolicy.systemPrompt()),
                    new PromptMessage(
                            ChatRole.USER,
                            GuardrailJudgePolicy.buildUserPayload(
                                    userQuestion, candidateResponse, projectRulesContext)
                    )
            );
            RoutingHints hints = new RoutingHints(
                    sensitiveProject ? RoutingPreference.PRIVATE : RoutingPreference.AUTO,
                    RoutingPurpose.JUDGE,
                    AssistantMode.DEFAULT,
                    EngineeringIntent.GENERAL_ENGINEERING,
                    TaskDifficulty.LOW,
                    sensitiveProject,
                    requestedModelId);
            ModelCompletionResult result = modelGateway.complete(
                    new GenerationRequest(modelId, messages, JUDGE_MAX_TOKENS, JUDGE_TEMPERATURE, hints)
            );
            return GuardrailJudgePolicy.parseVerdict(result == null ? "" : result.content());
        } catch (Exception ignored) {
            // Fail-open: 1st-layer deterministic OutputSecurityGuard remains enforced and chat never fails.
            return JudgeVerdict.APPROVED;
        }
    }
}
