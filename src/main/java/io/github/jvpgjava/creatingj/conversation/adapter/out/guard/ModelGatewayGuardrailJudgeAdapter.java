package io.github.jvpgjava.creatingj.conversation.adapter.out.guard;

import io.github.jvpgjava.creatingj.common.domain.GuardrailJudgePolicy;
import io.github.jvpgjava.creatingj.common.domain.GuardrailJudgePolicy.JudgeVerdict;
import io.github.jvpgjava.creatingj.conversation.application.port.out.GuardrailJudgePort;
import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.inference.domain.ChatRole;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.ModelCompletionResult;
import io.github.jvpgjava.creatingj.inference.domain.PromptMessage;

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
        if (!enabled || modelGateway == null) {
            return JudgeVerdict.APPROVED;
        }
        boolean hasRules = projectRulesContext != null && !projectRulesContext.isBlank();
        if (!GuardrailJudgePolicy.shouldInvokeJudge(candidateResponse, hasRules, hasOfficialDocs)) {
            return JudgeVerdict.APPROVED;
        }
        String modelId = dedicatedJudgeModel.isBlank() ? fallbackModelId : dedicatedJudgeModel;
        if (modelId == null || modelId.isBlank()) {
            return JudgeVerdict.APPROVED;
        }
        try {
            List<PromptMessage> messages = List.of(
                    new PromptMessage(ChatRole.SYSTEM, GuardrailJudgePolicy.systemPrompt()),
                    new PromptMessage(
                            ChatRole.USER,
                            GuardrailJudgePolicy.buildUserPayload(
                                    userQuestion, candidateResponse, projectRulesContext)
                    )
            );
            ModelCompletionResult result = modelGateway.complete(
                    new GenerationRequest(modelId, messages, JUDGE_MAX_TOKENS, JUDGE_TEMPERATURE)
            );
            return GuardrailJudgePolicy.parseVerdict(result == null ? "" : result.content());
        } catch (Exception ignored) {
            // Fail-open: 1st-layer deterministic OutputSecurityGuard remains enforced and chat never fails.
            return JudgeVerdict.APPROVED;
        }
    }
}
