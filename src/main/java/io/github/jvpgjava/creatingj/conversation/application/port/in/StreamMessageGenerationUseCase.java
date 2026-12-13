package io.github.jvpgjava.creatingj.conversation.application.port.in;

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
            ProjectId projectId
    ) {

        public StreamMessageCommand(UserId actorUserId, ConversationId conversationId, String content) {
            this(actorUserId, conversationId, content, null);
        }
    }
}
