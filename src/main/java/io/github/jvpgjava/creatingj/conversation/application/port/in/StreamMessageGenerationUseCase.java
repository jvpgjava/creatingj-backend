package io.github.jvpgjava.creatingj.conversation.application.port.in;

import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.conversation.domain.ConversationId;
import io.github.jvpgjava.creatingj.conversation.domain.GenerationStreamEvent;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;

import java.util.function.Consumer;

public interface StreamMessageGenerationUseCase {

    void execute(StreamMessageCommand command, Consumer<GenerationStreamEvent> sink);

    record StreamMessageCommand(
            UserId actorUserId,
            ConversationId conversationId,
            String content,
            ProjectId projectId,
            AssistantMode assistantMode
    ) {

        public StreamMessageCommand {
            assistantMode = assistantMode == null ? AssistantMode.DEFAULT : assistantMode;
        }

        public StreamMessageCommand(UserId actorUserId, ConversationId conversationId, String content) {
            this(actorUserId, conversationId, content, null, AssistantMode.DEFAULT);
        }

        public StreamMessageCommand(
                UserId actorUserId,
                ConversationId conversationId,
                String content,
                ProjectId projectId
        ) {
            this(actorUserId, conversationId, content, projectId, AssistantMode.DEFAULT);
        }
    }
}
