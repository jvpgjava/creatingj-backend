package io.github.jvpgjava.creatingj.conversation.application.usecase;

import io.github.jvpgjava.creatingj.audit.application.port.out.AuditPort;
import io.github.jvpgjava.creatingj.audit.domain.AuditAction;
import io.github.jvpgjava.creatingj.audit.domain.AuditEvent;
import io.github.jvpgjava.creatingj.common.application.port.out.ClockPort;
import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.common.domain.FollowUpSuggestionEngine;
import io.github.jvpgjava.creatingj.common.domain.GuardrailJudgePolicy;
import io.github.jvpgjava.creatingj.common.domain.MemoryLearningDetector;
import io.github.jvpgjava.creatingj.common.domain.OutputSecurityGuard;
import io.github.jvpgjava.creatingj.common.domain.PromptSecurityGuard;
import io.github.jvpgjava.creatingj.conversation.application.port.in.SendMessageUseCase;
import io.github.jvpgjava.creatingj.conversation.application.port.out.ConversationStorePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.GenerationStorePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.GuardrailJudgePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.MessageStorePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.OfficialDocsGroundingPort;
import io.github.jvpgjava.creatingj.conversation.domain.ChatMessage;
import io.github.jvpgjava.creatingj.conversation.domain.Conversation;
import io.github.jvpgjava.creatingj.conversation.domain.Generation;
import io.github.jvpgjava.creatingj.conversation.domain.ImageAttachment;
import io.github.jvpgjava.creatingj.conversation.domain.MessageRole;
import io.github.jvpgjava.creatingj.inference.application.port.in.EnforceQuotaAndRecordUsageUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.in.EnforceQuotaAndRecordUsageUseCase.RecordUsageCommand;
import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.ModelCompletionResult;
import io.github.jvpgjava.creatingj.inference.domain.ModelProviderException;
import io.github.jvpgjava.creatingj.inference.domain.PromptMessage;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;
import io.github.jvpgjava.creatingj.inference.domain.UsageOutcome;
import io.github.jvpgjava.creatingj.inference.domain.UsageSource;
import io.github.jvpgjava.creatingj.knowledge.application.port.in.SearchProjectKnowledgeUseCase;
import io.github.jvpgjava.creatingj.memory.application.port.in.LoadUserMemoryContextUseCase;
import io.github.jvpgjava.creatingj.project.application.port.in.LoadProjectRulesContextUseCase;
import io.github.jvpgjava.creatingj.project.application.port.in.LoadProjectSensitivityUseCase;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class SendMessageInteractor implements SendMessageUseCase {

    private final ConversationStorePort conversationStore;
    private final MessageStorePort messageStore;
    private final GenerationStorePort generationStore;
    private final ModelGatewayPort modelGateway;
    private final EnforceQuotaAndRecordUsageUseCase quotaUsage;
    private final AuditPort auditPort;
    private final ClockPort clock;
    private final int defaultMaxTokens;
    private final LoadUserMemoryContextUseCase userMemories;
    private final SearchProjectKnowledgeUseCase searchKnowledge;
    private final LoadProjectRulesContextUseCase projectRules;
    private final OfficialDocsGroundingPort officialDocsGrounding;
    private final GuardrailJudgePort guardrailJudge;
    private final String visionModel;
    private final LoadProjectSensitivityUseCase projectSensitivity;
    private final String defaultChatModel;

    public SendMessageInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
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

    public SendMessageInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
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

    public SendMessageInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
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

    public SendMessageInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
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
                modelGateway,
                quotaUsage,
                auditPort,
                clock,
                defaultMaxTokens,
                userMemories,
                searchKnowledge,
                projectRules,
                officialDocsGrounding,
                GuardrailJudgePort.NOOP
        );
    }

    public SendMessageInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
            ModelGatewayPort modelGateway,
            EnforceQuotaAndRecordUsageUseCase quotaUsage,
            AuditPort auditPort,
            ClockPort clock,
            int defaultMaxTokens,
            LoadUserMemoryContextUseCase userMemories,
            SearchProjectKnowledgeUseCase searchKnowledge,
            LoadProjectRulesContextUseCase projectRules,
            OfficialDocsGroundingPort officialDocsGrounding,
            GuardrailJudgePort guardrailJudge
    ) {
        this(
                conversationStore,
                messageStore,
                generationStore,
                modelGateway,
                quotaUsage,
                auditPort,
                clock,
                defaultMaxTokens,
                userMemories,
                searchKnowledge,
                projectRules,
                officialDocsGrounding,
                guardrailJudge,
                ImageMessageSupport.DEFAULT_VISION_MODEL
        );
    }

    public SendMessageInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
            ModelGatewayPort modelGateway,
            EnforceQuotaAndRecordUsageUseCase quotaUsage,
            AuditPort auditPort,
            ClockPort clock,
            int defaultMaxTokens,
            LoadUserMemoryContextUseCase userMemories,
            SearchProjectKnowledgeUseCase searchKnowledge,
            LoadProjectRulesContextUseCase projectRules,
            OfficialDocsGroundingPort officialDocsGrounding,
            GuardrailJudgePort guardrailJudge,
            String visionModel
    ) {
        this(conversationStore, messageStore, generationStore, modelGateway, quotaUsage, auditPort,
                clock, defaultMaxTokens, userMemories, searchKnowledge, projectRules,
                officialDocsGrounding, guardrailJudge, visionModel,
                LoadProjectSensitivityUseCase.NOOP, null);
    }

    public SendMessageInteractor(
            ConversationStorePort conversationStore,
            MessageStorePort messageStore,
            GenerationStorePort generationStore,
            ModelGatewayPort modelGateway,
            EnforceQuotaAndRecordUsageUseCase quotaUsage,
            AuditPort auditPort,
            ClockPort clock,
            int defaultMaxTokens,
            LoadUserMemoryContextUseCase userMemories,
            SearchProjectKnowledgeUseCase searchKnowledge,
            LoadProjectRulesContextUseCase projectRules,
            OfficialDocsGroundingPort officialDocsGrounding,
            GuardrailJudgePort guardrailJudge,
            String visionModel,
            LoadProjectSensitivityUseCase projectSensitivity,
            String defaultChatModel
    ) {
        this.conversationStore = conversationStore;
        this.messageStore = messageStore;
        this.generationStore = generationStore;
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
        this.guardrailJudge = guardrailJudge == null ? GuardrailJudgePort.NOOP : guardrailJudge;
        this.visionModel = ImageMessageSupport.resolveVisionModel(visionModel);
        this.projectSensitivity = projectSensitivity == null
                ? LoadProjectSensitivityUseCase.NOOP : projectSensitivity;
        this.defaultChatModel = defaultChatModel;
    }

    @Override
    public MessageExchangeResult execute(SendMessageCommand command) {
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

        Generation generation = generationStore.save(Generation.streaming(
                UUID.randomUUID(),
                conversation.id(),
                command.actorUserId(),
                userMessage.id(),
                effectiveModelId,
                startedAt
        ));

        PromptSecurityGuard.GuardVerdict inputVerdict = PromptSecurityGuard.inspectInput(command.content());
        int promptChars = command.content() == null ? 0 : command.content().length();
        TokenUsage reportedUsage = TokenUsage.empty();
        String actualModelId = effectiveModelId;
        int completionChars = 0;
        UsageOutcome outcome = UsageOutcome.FAILED;
        try {
            if (inputVerdict.blocked()) {
                Instant blockedAt = clock.now();
                String refusal = inputVerdict.refusalMessage();
                completionChars = refusal.length();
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
                int assistantSeq = messageStore.nextSequenceNumber(conversation.id());
                ChatMessage assistantMessage = messageStore.save(ChatMessage.create(
                        UUID.randomUUID(),
                        conversation.id(),
                        MessageRole.ASSISTANT,
                        refusal,
                        assistantSeq,
                        blockedAt
                ));
                Generation completed = generationStore.save(
                        generation.complete(assistantMessage.id(), new TokenUsage(0, 0, 0), blockedAt));
                conversationStore.save(conversation.touch(blockedAt));
                return new MessageExchangeResult(
                        userMessage,
                        assistantMessage,
                        completed,
                        List.of(),
                        List.of("input_blocked:" + inputVerdict.category().name())
                );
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

            ModelCompletionResult completion = modelGateway.complete(request);
            if (completion.modelId() != null && !completion.modelId().isBlank()) {
                actualModelId = completion.modelId();
            }
            Instant finishedAt = clock.now();
            OutputSecurityGuard.SanitizedOutput sanitized =
                    OutputSecurityGuard.inspectAndSanitize(completion.content(), true);
            List<String> combinedFlags = new ArrayList<>(sanitized.flags());
            String assistantContent = sanitized.content();
            if (!sanitized.replaced()) {
                GuardrailJudgePolicy.JudgeVerdict judgeVerdict = guardrailJudge.evaluate(
                        conversation.modelId(),
                        command.content(),
                        assistantContent,
                        projectCtx.rulesContext(),
                        !officialDocs.isBlank(),
                        sensitiveProject
                );
                if (judgeVerdict.violation()) {
                    combinedFlags.add("judge_violation:" + judgeVerdict.reason());
                    assistantContent = assistantContent + GuardrailJudgePolicy.formatAdvisoryBlock(judgeVerdict);
                }
            }
            if (!combinedFlags.isEmpty()) {
                auditPort.record(AuditEvent.of(
                        UUID.randomUUID(),
                        command.actorUserId().value(),
                        command.actorUserId().value(),
                        AuditAction.GUARDRAIL_TRIGGERED,
                        sanitized.replaced() ? "REPLACED" : "REDACTED",
                        "outputFlags=" + String.join(",", combinedFlags)
                                + " conversationId=" + conversation.id().value(),
                        finishedAt
                ));
            }

            reportedUsage = completion.usage();
            completionChars = assistantContent.length();
            outcome = UsageOutcome.COMPLETED;

            int assistantSeq = messageStore.nextSequenceNumber(conversation.id());
            ChatMessage assistantMessage = messageStore.save(ChatMessage.create(
                    UUID.randomUUID(),
                    conversation.id(),
                    MessageRole.ASSISTANT,
                    assistantContent,
                    assistantSeq,
                    finishedAt
            ));

            Generation completed = generationStore.save(generation.complete(
                    assistantMessage.id(), completion.usage(),
                    actualModelId, completion.providerId(), finishedAt));
            conversationStore.save(conversation.touch(finishedAt));
            List<String> followUps = new ArrayList<>(FollowUpSuggestionEngine.suggestFollowUps(
                    command.content(),
                    assistantContent,
                    sanitized.replaced()
            ));
            MemoryLearningDetector.detectRuleOrPreferenceSuggestion(command.content())
                    .ifPresent(followUps::add);
            return new MessageExchangeResult(
                    userMessage,
                    assistantMessage,
                    completed,
                    List.copyOf(followUps),
                    List.copyOf(combinedFlags)
            );
        } catch (ModelProviderException ex) {
            Instant failedAt = clock.now();
            ErrorCode code = ex.toErrorCode();
            generationStore.save(generation.fail(code.name(), failedAt));
            auditPort.record(AuditEvent.of(
                    UUID.randomUUID(),
                    command.actorUserId().value(),
                    command.actorUserId().value(),
                    AuditAction.PROVIDER_ERROR,
                    "FAILURE",
                    "Falha na comunicacao com o provedor de IA: " + code.name(),
                    failedAt
            ));
            throw new DomainException(code, ex.getMessage(), ex);
        } finally {
            long latencyMs = Math.max(0L, Duration.between(startedAt, clock.now()).toMillis());
            quotaUsage.recordAndRelease(new RecordUsageCommand(
                    command.actorUserId(),
                    conversation.id().value(),
                    generation.id(),
                    actualModelId,
                    UsageSource.CHAT_SYNC,
                    reportedUsage,
                    promptChars,
                    completionChars,
                    latencyMs,
                    outcome
            ));
        }
    }
}
