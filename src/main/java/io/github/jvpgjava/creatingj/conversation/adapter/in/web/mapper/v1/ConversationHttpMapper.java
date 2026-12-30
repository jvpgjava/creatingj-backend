package io.github.jvpgjava.creatingj.conversation.adapter.in.web.mapper.v1;

import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.ConversationHistoryResponse;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.ConversationSummaryResponse;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.ConversationsPageResponse;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.CreateConversationRequest;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.GenerationSummaryResponse;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.ImageAttachmentRequest;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.MessageExchangeResponse;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.MessageResponse;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.SendMessageRequest;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.SseGenerationEventPayload;
import io.github.jvpgjava.creatingj.conversation.application.port.in.CancelGenerationUseCase.CancelGenerationCommand;
import io.github.jvpgjava.creatingj.conversation.application.port.in.CreateConversationUseCase.CreateConversationCommand;
import io.github.jvpgjava.creatingj.conversation.application.port.in.GetConversationHistoryUseCase.ConversationHistory;
import io.github.jvpgjava.creatingj.conversation.application.port.in.ListConversationsUseCase.ConversationsPage;
import io.github.jvpgjava.creatingj.conversation.application.port.in.ListConversationsUseCase.ListConversationsQuery;
import io.github.jvpgjava.creatingj.conversation.application.port.in.SendMessageUseCase.MessageExchangeResult;
import io.github.jvpgjava.creatingj.conversation.application.port.in.SendMessageUseCase.SendMessageCommand;
import io.github.jvpgjava.creatingj.conversation.application.port.in.StreamMessageGenerationUseCase.StreamMessageCommand;
import io.github.jvpgjava.creatingj.conversation.domain.ChatMessage;
import io.github.jvpgjava.creatingj.conversation.domain.Conversation;
import io.github.jvpgjava.creatingj.conversation.domain.ConversationId;
import io.github.jvpgjava.creatingj.conversation.domain.Generation;
import io.github.jvpgjava.creatingj.conversation.domain.GenerationStreamEvent;
import io.github.jvpgjava.creatingj.conversation.domain.ImageAttachment;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.inference.domain.RoutingPreference;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public final class ConversationHttpMapper {

    public CreateConversationCommand toCreateCommand(UserId actorId, CreateConversationRequest request) {
        return new CreateConversationCommand(actorId, request.title(), request.modelId());
    }

    public ListConversationsQuery toListQuery(UserId actorId, int page, int size) {
        return new ListConversationsQuery(actorId, page, size);
    }

    public SendMessageCommand toSendMessageCommand(
            UserId actorId,
            String conversationIdRaw,
            SendMessageRequest request
    ) {
        ProjectId projectId = (request.projectId() == null || request.projectId().isBlank())
                ? null
                : ProjectId.parse(request.projectId());
        return new SendMessageCommand(
                actorId,
                ConversationId.fromString(conversationIdRaw),
                request.content(),
                projectId,
                AssistantMode.parseOrDefault(request.assistantMode()),
                toAttachments(request),
                RoutingPreference.parseOrDefault(request.routingPreference())
        );
    }

    public StreamMessageCommand toStreamCommand(
            UserId actorId,
            String conversationIdRaw,
            SendMessageRequest request
    ) {
        ProjectId projectId = (request.projectId() == null || request.projectId().isBlank())
                ? null
                : ProjectId.parse(request.projectId());
        return new StreamMessageCommand(
                actorId,
                ConversationId.fromString(conversationIdRaw),
                request.content(),
                projectId,
                AssistantMode.parseOrDefault(request.assistantMode()),
                toAttachments(request),
                RoutingPreference.parseOrDefault(request.routingPreference())
        );
    }

    public CancelGenerationCommand toCancelCommand(
            UserId actorId,
            String conversationIdRaw,
            String generationIdRaw
    ) {
        return new CancelGenerationCommand(
                actorId,
                ConversationId.fromString(conversationIdRaw),
                parseUuid(generationIdRaw)
        );
    }

    public ConversationSummaryResponse toSummary(Conversation conversation) {
        return new ConversationSummaryResponse(
                conversation.id().value().toString(),
                conversation.title(),
                conversation.modelId(),
                conversation.createdAt(),
                conversation.updatedAt()
        );
    }

    public ConversationsPageResponse toPage(ConversationsPage page) {
        return new ConversationsPageResponse(
                page.items().stream().map(this::toSummary).toList(),
                page.page(),
                page.size(),
                page.totalElements()
        );
    }

    public ConversationHistoryResponse toHistory(ConversationHistory history) {
        return new ConversationHistoryResponse(
                toSummary(history.conversation()),
                history.messages().stream().map(this::toMessage).toList(),
                history.generations().stream().map(this::toGeneration).toList()
        );
    }

    public MessageExchangeResponse toExchange(MessageExchangeResult result) {
        return new MessageExchangeResponse(
                toMessage(result.userMessage()),
                toMessage(result.assistantMessage()),
                toGeneration(result.generation()),
                result.followUpSuggestions(),
                result.guardrailFlags()
        );
    }

    public MessageResponse toMessage(ChatMessage message) {
        return new MessageResponse(
                message.id().toString(),
                message.role().name(),
                message.content(),
                message.sequenceNum(),
                message.createdAt()
        );
    }

    public GenerationSummaryResponse toGeneration(Generation generation) {
        return new GenerationSummaryResponse(
                generation.id().toString(),
                generation.modelId(),
                generation.providerId(),
                generation.status().name(),
                generation.promptTokens(),
                generation.completionTokens(),
                generation.totalTokens(),
                generation.errorCode(),
                generation.createdAt(),
                generation.completedAt()
        );
    }

    public SseGenerationEventPayload toSsePayload(GenerationStreamEvent event) {
        return new SseGenerationEventPayload(
                event.generationId().toString(),
                event.status().name(),
                event.delta(),
                event.assistantMessageId() == null ? null : event.assistantMessageId().toString(),
                event.promptTokens(),
                event.completionTokens(),
                event.totalTokens(),
                event.errorCode(),
                event.errorMessage(),
                event.modelId(),
                event.providerId()
        );
    }

    /**
     * Validacao sincrona na borda HTTP, antes de qualquer streaming comecar:
     * anexo invalido vira 400 com a razao, nos dois endpoints de mensagem.
     * A contagem e conferida antes de decodificar qualquer imagem.
     */
    private static List<ImageAttachment> toAttachments(SendMessageRequest request) {
        List<ImageAttachmentRequest> raw = request.attachments();
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        if (raw.size() > ImageAttachment.MAX_ATTACHMENTS_PER_MESSAGE) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR,
                    "Limite de " + ImageAttachment.MAX_ATTACHMENTS_PER_MESSAGE
                            + " imagens por mensagem; remova um anexo.");
        }
        return raw.stream()
                .map(attachment -> {
                    if (attachment == null) {
                        throw new DomainException(ErrorCode.VALIDATION_ERROR,
                                "Anexo de imagem vazio na mensagem. Anexe a imagem novamente.");
                    }
                    return ImageAttachment.of(attachment.name(), attachment.mime(), attachment.dataBase64());
                })
                .toList();
    }

    private static UUID parseUuid(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "generationId invalido.");
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "generationId invalido.", ex);
        }
    }
}
