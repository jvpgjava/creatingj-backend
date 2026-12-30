package io.github.jvpgjava.creatingj.conversation.application.usecase;

import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.common.domain.EngineeringIntentRouter.EngineeringIntent;
import io.github.jvpgjava.creatingj.inference.domain.ProviderRouter;
import io.github.jvpgjava.creatingj.inference.domain.RoutingHints;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPreference;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPurpose;

/**
 * Monta os sinais de roteamento do chat. O modelo gravado na conversa so
 * vira "modelo solicitado" quando difere do padrao de chat/visao do
 * servidor; com o padrao, quem escolhe e o harness (Auto/Rapido/
 * Qualidade/Privado, intencao, modo e dificuldade).
 */
final class ChatRoutingHints {

    private ChatRoutingHints() {
    }

    static RoutingHints build(
            RoutingPreference preference,
            AssistantMode assistantMode,
            EngineeringIntent intent,
            int promptChars,
            boolean hasImages,
            boolean sensitiveProject,
            String conversationModelId,
            String defaultChatModel,
            String visionModel
    ) {
        String requested = null;
        if (conversationModelId != null && !conversationModelId.isBlank()
                && !conversationModelId.equals(defaultChatModel)
                && !conversationModelId.equals(visionModel)) {
            requested = conversationModelId;
        }
        return new RoutingHints(
                preference,
                RoutingPurpose.CHAT,
                assistantMode,
                intent,
                ProviderRouter.estimateDifficulty(intent, assistantMode, promptChars, hasImages),
                sensitiveProject,
                requested);
    }
}
