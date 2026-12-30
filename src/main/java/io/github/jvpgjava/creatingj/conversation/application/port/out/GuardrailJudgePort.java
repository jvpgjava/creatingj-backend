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

    /** Projeto sensivel: o juiz tambem so pode ir para provedor sem treino. */
    default JudgeVerdict evaluate(
            String fallbackModelId,
            String userQuestion,
            String candidateResponse,
            String projectRulesContext,
            boolean hasOfficialDocs,
            boolean sensitiveProject
    ) {
        return evaluate(fallbackModelId, userQuestion, candidateResponse, projectRulesContext,
                hasOfficialDocs);
    }
}
