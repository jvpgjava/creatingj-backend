package io.github.jvpgjava.creatingj.conversation.application.usecase;

import io.github.jvpgjava.creatingj.audit.application.port.out.AuditPort;
import io.github.jvpgjava.creatingj.audit.domain.AuditAction;
import io.github.jvpgjava.creatingj.audit.domain.AuditEvent;
import io.github.jvpgjava.creatingj.common.application.port.out.ClockPort;
import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.common.domain.OutputSecurityGuard;
import io.github.jvpgjava.creatingj.common.domain.PromptSecurityGuard;
import io.github.jvpgjava.creatingj.common.domain.StreamingBlockOutputGuard;
import io.github.jvpgjava.creatingj.conversation.application.port.in.StreamMessageGenerationUseCase;
import io.github.jvpgjava.creatingj.conversation.application.port.out.ActiveGenerationRegistryPort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.ConversationStorePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.GenerationStorePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.MessageStorePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.OfficialDocsGroundingPort;
import io.github.jvpgjava.creatingj.conversation.domain.ChatMessage;
import io.github.jvpgjava.creatingj.conversation.domain.Conversation;
import io.github.jvpgjava.creatingj.conversation.domain.Generation;
import io.github.jvpgjava.creatingj.conversation.domain.GenerationStreamEvent;
import io.github.jvpgjava.creatingj.conversation.domain.ImageAttachment;
import io.github.jvpgjava.creatingj.conversation.domain.MessageRole;
import io.github.jvpgjava.creatingj.inference.application.port.in.EnforceQuotaAndRecordUsageUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.in.EnforceQuotaAndRecordUsageUseCase.RecordUsageCommand;
import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.ModelCompletionResult;
import io.github.jvpgjava.creatingj.inference.domain.ModelProviderException;
import io.github.jvpgjava.creatingj.inference.domain.PromptMessage;
import io.github.jvpgjava.creatingj.inference.domain.ProviderFailureKind;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;
import io.github.jvpgjava.creatingj.inference.domain.UsageOutcome;
import io.github.jvpgjava.creatingj.inference.domain.UsageSource;
import io.github.jvpgjava.creatingj.knowledge.application.port.in.SearchProjectKnowledgeUseCase;
import io.github.jvpgjava.creatingj.memory.application.port.in.LoadUserMemoryContextUseCase;
import io.github.jvpgjava.creatingj.project.application.port.in.LoadProjectRulesContextUseCase;
import io.github.jvpgjava.creatingj.project.application.port.in.LoadProjectSensitivityUseCase;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public final class StreamMessageGenerationInteractor implements StreamMessageGenerationUseCase {

    private final ConversationStorePort conversationStore;
    private final MessageStorePort messageStore;
    private final GenerationStorePort generationStore;
    private final ActiveGenerationRegistryPort activeRegistry;
    private final ModelGatewayPort modelGateway;
    private final EnforceQuotaAndRecordUsageUseCase quotaUsage;
    private final AuditPort auditPort;
    private final ClockPort clock;
    private final int defaultMaxTokens;
    private final LoadUserMemoryContextUseCase userMemories;
    private final SearchProjectKnowledgeUseCase searchKnowledge;
    private final LoadProjectRulesContextUseCase projectRules;
    private final OfficialDocsGroundingPort officialDocsGrounding;
    private final String visionModel;
    private final LoadProjectSensitivityUseCase projectSensitivity;
    private final String defaultChatModel;

    public StreamMessageGenerationInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
            ActiveGenerationRegistryPort activeRegistry,
            ModelGatewayPort modelGateway,
            EnforceQuotaAndRecordUsageUseCase quotaUsage,
            AuditPort auditPort,
            ClockPort clock,
            int defaultMaxTokens
    ) {
        this(
                conversationStore,
                messageStore,
                generationStore,
                activeRegistry,
                modelGateway,
                quotaUsage,
                auditPort,
                clock,
                defaultMaxTokens,
                LoadUserMemoryContextUseCase.NOOP,
                null,
                LoadProjectRulesContextUseCase.NOOP
        );
    }

    public StreamMessageGenerationInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
            ActiveGenerationRegistryPort activeRegistry,
            ModelGatewayPort modelGateway,
            EnforceQuotaAndRecordUsageUseCase quotaUsage,
            AuditPort auditPort,
            ClockPort clock,
            int defaultMaxTokens,
            LoadUserMemoryContextUseCase userMemories
    ) {
        this(
                conversationStore,
                messageStore,
                generationStore,
                activeRegistry,
                modelGateway,
                quotaUsage,
                auditPort,
                clock,
                defaultMaxTokens,
                userMemories,
                null,
                LoadProjectRulesContextUseCase.NOOP
        );
    }

    public StreamMessageGenerationInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
            ActiveGenerationRegistryPort activeRegistry,
            ModelGatewayPort modelGateway,
            EnforceQuotaAndRecordUsageUseCase quotaUsage,
            AuditPort auditPort,
            ClockPort clock,
            int defaultMaxTokens,
            LoadUserMemoryContextUseCase userMemories,
            SearchProjectKnowledgeUseCase searchKnowledge,
            LoadProjectRulesContextUseCase projectRules
    ) {
        this(
                conversationStore,
                messageStore,
                generationStore,
                activeRegistry,
                modelGateway,
                quotaUsage,
                auditPort,
                clock,
                defaultMaxTokens,
                userMemories,
                searchKnowledge,
                projectRules,
                OfficialDocsGroundingPort.NOOP
        );
    }

    public StreamMessageGenerationInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
            ActiveGenerationRegistryPort activeRegistry,
            ModelGatewayPort modelGateway,
            EnforceQuotaAndRecordUsageUseCase quotaUsage,
            AuditPort auditPort,
            ClockPort clock,
            int defaultMaxTokens,
            LoadUserMemoryContextUseCase userMemories,
            SearchProjectKnowledgeUseCase searchKnowledge,
            LoadProjectRulesContextUseCase projectRules,
            OfficialDocsGroundingPort officialDocsGrounding
    ) {
        this(
                conversationStore,
                messageStore,
                generationStore,
                activeRegistry,
                modelGateway,
                quotaUsage,
                auditPort,
                clock,
                defaultMaxTokens,
                userMemories,
                searchKnowledge,
                projectRules,
                officialDocsGrounding,
                ImageMessageSupport.DEFAULT_VISION_MODEL
        );
    }

    public StreamMessageGenerationInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
            ActiveGenerationRegistryPort activeRegistry,
            ModelGatewayPort modelGateway,
            EnforceQuotaAndRecordUsageUseCase quotaUsage,
            AuditPort auditPort,
            ClockPort clock,
            int defaultMaxTokens,
            LoadUserMemoryContextUseCase userMemories,
            SearchProjectKnowledgeUseCase searchKnowledge,
            LoadProjectRulesContextUseCase projectRules,
            OfficialDocsGroundingPort officialDocsGrounding,
            String visionModel
    ) {
        this(conversationStore, messageStore, generationStore, activeRegistry, modelGateway,
                quotaUsage, auditPort, clock, defaultMaxTokens, userMemories, searchKnowledge,
                projectRules, officialDocsGrounding, visionModel,
                LoadProjectSensitivityUseCase.NOOP, null);
    }

    public StreamMessageGenerationInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
            ActiveGenerationRegistryPort activeRegistry,
            ModelGatewayPort modelGateway,
            EnforceQuotaAndRecordUsageUseCase quotaUsage,
            AuditPort auditPort,
            ClockPort clock,
            int defaultMaxTokens,
            LoadUserMemoryContextUseCase userMemories,
            SearchProjectKnowledgeUseCase searchKnowledge,
            LoadProjectRulesContextUseCase projectRules,
            OfficialDocsGroundingPort officialDocsGrounding,
            String visionModel,
            LoadProjectSensitivityUseCase projectSensitivity,
            String defaultChatModel
    ) {
        this.conversationStore = conversationStore;
        this.messageStore = messageStore;
        this.generationStore = generationStore;
        this.activeRegistry = activeRegistry;
        this.modelGateway = modelGateway;
        this.quotaUsage = quotaUsage;
        this.auditPort = auditPort;
        this.clock = clock;
        this.defaultMaxTokens = defaultMaxTokens;
        this.userMemories = userMemories == null ? LoadUserMemoryContextUseCase.NOOP : userMemories;
        this.searchKnowledge = searchKnowledge;
        this.projectRules = projectRules == null ? LoadProjectRulesContextUseCase.NOOP : projectRules;
        this.officialDocsGrounding = officialDocsGrounding == null
                ? OfficialDocsGroundingPort.NOOP
                : officialDocsGrounding;
        this.visionModel = ImageMessageSupport.resolveVisionModel(visionModel);
        this.projectSensitivity = projectSensitivity == null
                ? LoadProjectSensitivityUseCase.NOOP : projectSensitivity;
        this.defaultChatModel = defaultChatModel;
    }

    @Override
    public void execute(StreamMessageCommand command, Consumer<GenerationStreamEvent> sink) {
        Conversation conversation = conversationStore.findByIdAndOwner(command.conversationId(), command.actorUserId())
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Conversa nao encontrada."));

        quotaUsage.acquirePermit(command.actorUserId());
        Instant startedAt = clock.now();
        String effectiveModelId = ImageMessageSupport.effectiveModelId(
                conversation.modelId(), visionModel, command.attachments());

        int userSeq = messageStore.nextSequenceNumber(conversation.id());
        ChatMessage userMessage = messageStore.save(ChatMessage.create(
                UUID.randomUUID(),
                conversation.id(),
                MessageRole.USER,
                ImageAttachment.contentWithNotes(command.content(), command.attachments()),
                userSeq,
                startedAt
        ));

        UUID generationId = UUID.randomUUID();
        Generation generation = generationStore.save(Generation.streaming(
                generationId,
                conversation.id(),
                command.actorUserId(),
                userMessage.id(),
                effectiveModelId,
                startedAt
        ));

        PromptSecurityGuard.GuardVerdict inputVerdict = PromptSecurityGuard.inspectInput(command.content());
        int promptChars = command.content() == null ? 0 : command.content().length();
        activeRegistry.register(generationId);
        AtomicInteger eventSeq = new AtomicInteger(1);
        StringBuilder partial = new StringBuilder();
        TokenUsage reportedUsage = TokenUsage.empty();
        String actualModelId = effectiveModelId;
        UsageOutcome outcome = UsageOutcome.FAILED;
        try {
            sink.accept(GenerationStreamEvent.started(generationId, eventSeq.getAndIncrement()));

            if (inputVerdict.blocked()) {
                Instant blockedAt = clock.now();
                String refusal = inputVerdict.refusalMessage();
                partial.append(refusal);
                outcome = UsageOutcome.COMPLETED;
                auditPort.record(AuditEvent.of(
                        UUID.randomUUID(),
                        command.actorUserId().value(),
                        command.actorUserId().value(),
                        AuditAction.GUARDRAIL_TRIGGERED,
                        "BLOCKED",
                        "category=" + inputVerdict.category() + " conversationId=" + conversation.id().value(),
                        blockedAt
                ));
                sink.accept(GenerationStreamEvent.delta(generationId, eventSeq.getAndIncrement(), refusal));
                int assistantSeq = messageStore.nextSequenceNumber(conversation.id());
                ChatMessage assistantMessage = messageStore.save(ChatMessage.create(
                        UUID.randomUUID(),
                        conversation.id(),
                        MessageRole.ASSISTANT,
                        refusal,
                        assistantSeq,
                        blockedAt
                ));
                TokenUsage zeroUsage = new TokenUsage(0, 0, 0);
                generationStore.save(generation.complete(assistantMessage.id(), zeroUsage, blockedAt));
                conversationStore.save(conversation.touch(blockedAt));
                sink.accept(GenerationStreamEvent.completed(
                        generationId, eventSeq.getAndIncrement(), assistantMessage.id(), zeroUsage));
                return;
            }

            List<ChatMessage> history = messageStore.findByConversationOrderBySequenceAsc(conversation.id());
            String memoryContext = userMemories.formatActiveMemories(command.actorUserId());
            ChatProjectContextResolver.ResolvedProjectContext projectCtx = ChatProjectContextResolver.resolve(
                    command.actorUserId(),
                    command.projectId(),
                    command.content(),
                    history,
                    searchKnowledge,
                    projectRules
            );
            String officialDocs = officialDocsGrounding.fetchOfficialDocsContext(
                    command.content(),
                    !projectCtx.ragContext().isBlank()
            );
            PromptWindowAssembler.AssembledPrompt assembled = PromptWindowAssembler.assembleDetailed(
                    history,
                    memoryContext,
                    projectCtx.rulesContext(),
                    projectCtx.ragContext(),
                    officialDocs,
                    command.assistantMode(),
                    ImageMessageSupport.toPromptImages(command.attachments())
            );
            List<PromptMessage> promptMessages = assembled.messages();
            promptChars = promptMessages.stream().mapToInt(m -> m.content().length()).sum();
            boolean sensitiveProject = projectSensitivity.isSensitive(
                    command.actorUserId(), command.projectId());
            GenerationRequest request = new GenerationRequest(
                    effectiveModelId,
                    promptMessages,
                    defaultMaxTokens,
                    assembled.routeProfile().recommendedTemperature(),
                    ChatRoutingHints.build(
                            command.routingPreference(),
                            command.assistantMode(),
                            assembled.routeProfile().intent(),
                            promptChars,
                            !command.attachments().isEmpty(),
                            sensitiveProject,
                            conversation.modelId(),
                            defaultChatModel,
                            visionModel)
            );

            StreamingBlockOutputGuard blockGuard = new StreamingBlockOutputGuard();
            ModelCompletionResult result = modelGateway.stream(
                    request,
                    chunk -> {
                        if (chunk.deltaText() != null && !chunk.deltaText().isEmpty()) {
                            partial.append(chunk.deltaText());
                            for (String safeBlock : blockGuard.feed(chunk.deltaText())) {
                                sink.accept(GenerationStreamEvent.delta(
                                        generationId, eventSeq.getAndIncrement(), safeBlock));
                            }
                        }
                    },
                    () -> activeRegistry.isCancelled(generationId)
            );
            for (String remainingBlock : blockGuard.finish()) {
                sink.accept(GenerationStreamEvent.delta(
                        generationId, eventSeq.getAndIncrement(), remainingBlock));
            }

            Instant finishedAt = clock.now();
            String finalContent = blockGuard.releasedContent();
            if ("(sem resposta textual)".equals(finalContent)
                    && result.content() != null && !result.content().isBlank()) {
                OutputSecurityGuard.SanitizedOutput fallbackSanitized =
                        OutputSecurityGuard.inspectAndSanitize(result.content());
                finalContent = fallbackSanitized.content();
            }
            if (!blockGuard.flags().isEmpty()) {
                auditPort.record(AuditEvent.of(
                        UUID.randomUUID(),
                        command.actorUserId().value(),
                        command.actorUserId().value(),
                        AuditAction.GUARDRAIL_TRIGGERED,
                        blockGuard.replacedByRefusal() ? "REPLACED" : "REDACTED",
                        "outputFlags=" + String.join(",", blockGuard.flags())
                                + " conversationId=" + conversation.id().value(),
                        finishedAt
                ));
            }

            reportedUsage = result.usage();
            if (result.modelId() != null && !result.modelId().isBlank()) {
                actualModelId = result.modelId();
            }
            outcome = UsageOutcome.COMPLETED;

            int assistantSeq = messageStore.nextSequenceNumber(conversation.id());
            ChatMessage assistantMessage = messageStore.save(ChatMessage.create(
                    UUID.randomUUID(),
                    conversation.id(),
                    MessageRole.ASSISTANT,
                    finalContent,
                    assistantSeq,
                    finishedAt
            ));

            generationStore.save(generation.complete(
                    assistantMessage.id(), result.usage(),
                    actualModelId, result.providerId(), finishedAt));
            conversationStore.save(conversation.touch(finishedAt));
            sink.accept(GenerationStreamEvent.completed(
                    generationId, eventSeq.getAndIncrement(), assistantMessage.id(), result.usage(),
                    actualModelId, result.providerId()));
        } catch (ModelProviderException ex) {
            Instant endedAt = clock.now();
            if (ex.failureKind() == ProviderFailureKind.CANCELLED || activeRegistry.isCancelled(generationId)) {
                outcome = UsageOutcome.CANCELLED;
                UUID partialMsgId = persistPartialIfPresent(conversation, partial.toString(), endedAt);
                generationStore.save(generation.cancel(partialMsgId, endedAt));
                sink.accept(GenerationStreamEvent.cancelled(generationId, eventSeq.getAndIncrement()));
            } else {
                ErrorCode code = ex.toErrorCode();
                generationStore.save(generation.fail(code.name(), endedAt));
                auditPort.record(AuditEvent.of(
                        UUID.randomUUID(),
                        command.actorUserId().value(),
                        command.actorUserId().value(),
                        AuditAction.PROVIDER_ERROR,
                        "FAILURE",
                        "Falha de streaming com provedor de IA: " + code.name(),
                        endedAt
                ));
                sink.accept(GenerationStreamEvent.failed(
                        generationId, eventSeq.getAndIncrement(), code.name(), ex.getMessage()));
            }
        } finally {
            activeRegistry.unregister(generationId);
            long latencyMs = Math.max(0L, Duration.between(startedAt, clock.now()).toMillis());
            quotaUsage.recordAndRelease(new RecordUsageCommand(
                    command.actorUserId(),
                    conversation.id().value(),
                    generationId,
                    actualModelId,
                    UsageSource.CHAT_STREAM,
                    reportedUsage,
                    promptChars,
                    partial.length(),
                    latencyMs,
                    outcome
            ));
        }
    }

    private UUID persistPartialIfPresent(Conversation conversation, String partialText, Instant now) {
        if (partialText == null || partialText.isBlank()) {
            return null;
        }
        String sanitizedPartial = OutputSecurityGuard.inspectAndSanitize(partialText).content();
        int seq = messageStore.nextSequenceNumber(conversation.id());
        ChatMessage partialMessage = messageStore.save(ChatMessage.create(
                UUID.randomUUID(),
                conversation.id(),
                MessageRole.ASSISTANT,
                sanitizedPartial,
                seq,
                now
        ));
        return partialMessage.id();
    }
}
