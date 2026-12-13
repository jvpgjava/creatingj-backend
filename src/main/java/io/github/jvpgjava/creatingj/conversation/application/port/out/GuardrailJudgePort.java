package io.github.jvpgjava.creatingj.conversation.application.port.out;

import io.github.jvpgjava.creatingj.common.domain.GuardrailJudgePolicy.JudgeVerdict;

public interface GuardrailJudgePort {

    GuardrailJudgePort NOOP = (modelId, userQuestion, candidateResponse, projectRules, hasOfficialDocs)
            -> JudgeVerdict.APPROVED;

    JudgeVerdict evaluate(
            String fallbackModelId,
            String userQuestion,
            String candidateResponse,
            String projectRulesContext,
            boolean hasOfficialDocs
    );
}
