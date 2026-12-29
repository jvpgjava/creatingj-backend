package io.github.jvpgjava.creatingj.conversation.application.port.in;

import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.conversation.domain.ConversationId;
import io.github.jvpgjava.creatingj.conversation.domain.GenerationStreamEvent;
import io.github.jvpgjava.creatingj.conversation.domain.ImageAttachment;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;

import java.util.List;
import java.util.function.Consumer;

public interface StreamMessageGenerationUseCase {

    void execute(StreamMessageCommand command, Consumer<GenerationStreamEvent> sink);

    record StreamMessageCommand(
            UserId actorUserId,
            ConversationId conversationId,
            String content,
            ProjectId projectId,
            AssistantMode assistantMode,
            List<ImageAttachment> attachments
    ) {

        public StreamMessageCommand {
            assistantMode = assistantMode == null ? AssistantMode.DEFAULT : assistantMode;
            attachments = attachments == null ? List.of() : List.copyOf(attachments);
        }

        public StreamMessageCommand(UserId actorUserId, ConversationId conversationId, String content) {
            this(actorUserId, conversationId, content, null, AssistantMode.DEFAULT, List.of());
        }

        public StreamMessageCommand(
                UserId actorUserId,
                ConversationId conversationId,
                String content,
                ProjectId projectId
        ) {
            this(actorUserId, conversationId, content, projectId, AssistantMode.DEFAULT, List.of());
        }

        public StreamMessageCommand(
                UserId actorUserId,
                ConversationId conversationId,
                String content,
                ProjectId projectId,
                AssistantMode assistantMode
        ) {
            this(actorUserId, conversationId, content, projectId, assistantMode, List.of());
        }
    }
}
