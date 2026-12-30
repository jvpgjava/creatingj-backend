package io.github.jvpgjava.creatingj.conversation.application.port.in;

import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.conversation.domain.ChatMessage;
import io.github.jvpgjava.creatingj.conversation.domain.ConversationId;
import io.github.jvpgjava.creatingj.conversation.domain.Generation;
import io.github.jvpgjava.creatingj.conversation.domain.ImageAttachment;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPreference;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;

import java.util.List;

public interface SendMessageUseCase {

    MessageExchangeResult execute(SendMessageCommand command);

    record SendMessageCommand(
            UserId actorUserId,
            ConversationId conversationId,
            String content,
            ProjectId projectId,
            AssistantMode assistantMode,
            List<ImageAttachment> attachments,
            RoutingPreference routingPreference
    ) {

        public SendMessageCommand {
            assistantMode = assistantMode == null ? AssistantMode.DEFAULT : assistantMode;
            attachments = attachments == null ? List.of() : List.copyOf(attachments);
            routingPreference = routingPreference == null ? RoutingPreference.AUTO : routingPreference;
        }

        public SendMessageCommand(UserId actorUserId, ConversationId conversationId, String content) {
            this(actorUserId, conversationId, content, null, AssistantMode.DEFAULT, List.of(),
                    RoutingPreference.AUTO);
        }

        public SendMessageCommand(
                UserId actorUserId,
                ConversationId conversationId,
                String content,
                ProjectId projectId
        ) {
            this(actorUserId, conversationId, content, projectId, AssistantMode.DEFAULT, List.of(),
                    RoutingPreference.AUTO);
        }

        public SendMessageCommand(
                UserId actorUserId,
                ConversationId conversationId,
                String content,
                ProjectId projectId,
                AssistantMode assistantMode,
                List<ImageAttachment> attachments
        ) {
            this(actorUserId, conversationId, content, projectId, assistantMode, attachments,
                    RoutingPreference.AUTO);
        }

        public SendMessageCommand(
                UserId actorUserId,
                ConversationId conversationId,
                String content,
                ProjectId projectId,
                AssistantMode assistantMode
        ) {
            this(actorUserId, conversationId, content, projectId, assistantMode, List.of(),
                    RoutingPreference.AUTO);
        }
    }

    record MessageExchangeResult(
            ChatMessage userMessage,
            ChatMessage assistantMessage,
            Generation generation,
            List<String> followUpSuggestions,
            List<String> guardrailFlags
    ) {

        public MessageExchangeResult {
            followUpSuggestions = followUpSuggestions == null ? List.of() : List.copyOf(followUpSuggestions);
            guardrailFlags = guardrailFlags == null ? List.of() : List.copyOf(guardrailFlags);
        }

        public MessageExchangeResult(
                ChatMessage userMessage,
                ChatMessage assistantMessage,
                Generation generation
        ) {
            this(userMessage, assistantMessage, generation, List.of(), List.of());
        }
    }
}
