package io.github.jvpgjava.creatingj.conversation;

import io.github.jvpgjava.creatingj.audit.application.port.out.AuditPort;
import io.github.jvpgjava.creatingj.common.application.port.out.ClockPort;
import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.conversation.application.port.in.SendMessageUseCase.SendMessageCommand;
import io.github.jvpgjava.creatingj.conversation.application.port.in.StreamMessageGenerationUseCase.StreamMessageCommand;
import io.github.jvpgjava.creatingj.conversation.application.port.out.ActiveGenerationRegistryPort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.ConversationStorePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.GenerationStorePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.GuardrailJudgePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.MessageStorePort;
import io.github.jvpgjava.creatingj.conversation.application.port.out.OfficialDocsGroundingPort;
import io.github.jvpgjava.creatingj.conversation.application.usecase.SendMessageInteractor;
import io.github.jvpgjava.creatingj.conversation.application.usecase.StreamMessageGenerationInteractor;
import io.github.jvpgjava.creatingj.conversation.domain.ChatMessage;
import io.github.jvpgjava.creatingj.conversation.domain.Conversation;
import io.github.jvpgjava.creatingj.conversation.domain.ConversationId;
import io.github.jvpgjava.creatingj.conversation.domain.Generation;
import io.github.jvpgjava.creatingj.conversation.domain.GenerationStreamEvent;
import io.github.jvpgjava.creatingj.conversation.domain.ImageAttachment;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.inference.application.port.in.EnforceQuotaAndRecordUsageUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.inference.domain.ChatRole;
import io.github.jvpgjava.creatingj.inference.domain.GenerationChunk;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.ModelCompletionResult;
import io.github.jvpgjava.creatingj.inference.domain.ModelProviderException;
import io.github.jvpgjava.creatingj.inference.domain.PromptMessage;
import io.github.jvpgjava.creatingj.inference.domain.ProviderFailureKind;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;
import io.github.jvpgjava.creatingj.inference.domain.UsageRecord;
import io.github.jvpgjava.creatingj.memory.application.port.in.LoadUserMemoryContextUseCase;
import io.github.jvpgjava.creatingj.project.application.port.in.LoadProjectRulesContextUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

class ImageMessageFlowTest {

    private static final Instant NOW = Instant.parse("2026-12-29T11:00:00Z");
    private static final byte[] PNG_HEADER = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    private InMemoryConversationStore conversationStore;
    private InMemoryMessageStore messageStore;
    private InMemoryGenerationStore generationStore;
    private CapturingGateway gateway;
    private List<EnforceQuotaAndRecordUsageUseCase.RecordUsageCommand> usageRecords;
    private int permitsAcquired;
    private UserId alice;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        conversationStore = new InMemoryConversationStore();
        messageStore = new InMemoryMessageStore();
        generationStore = new InMemoryGenerationStore();
        gateway = new CapturingGateway();
        usageRecords = new ArrayList<>();
        permitsAcquired = 0;
        alice = UserId.newId();
        conversation = conversationStore.save(Conversation.create(
                ConversationId.fromString(UUID.randomUUID().toString()),
                alice, "Chat", "z-ai/glm-5.3-flash", NOW));
    }

    private EnforceQuotaAndRecordUsageUseCase quota() {
        return new EnforceQuotaAndRecordUsageUseCase() {
            @Override
            public void acquirePermit(UserId userId) {
                permitsAcquired++;
            }

            @Override
            public UsageRecord recordAndRelease(RecordUsageCommand command) {
                usageRecords.add(command);
                return new UsageRecord(UUID.randomUUID(), command.userId(), command.conversationId(),
                        command.generationId(), command.modelId(), command.source(), 0, 0, 0, true, 0,
                        command.outcome(), NOW);
            }
        };
    }

    private SendMessageInteractor sendInteractor(String visionModel) {
        ClockPort clock = () -> NOW;
        AuditPort audit = event -> { };
        return new SendMessageInteractor(
                conversationStore, messageStore, generationStore, gateway, quota(), audit, clock, 2048,
                LoadUserMemoryContextUseCase.NOOP, null, LoadProjectRulesContextUseCase.NOOP,
                OfficialDocsGroundingPort.NOOP, GuardrailJudgePort.NOOP, visionModel);
    }

    private StreamMessageGenerationInteractor streamInteractor() {
        ClockPort clock = () -> NOW;
        AuditPort audit = event -> { };
        return new StreamMessageGenerationInteractor(
                conversationStore, messageStore, generationStore, new InMemoryActiveRegistry(),
                gateway, quota(), audit, clock, 2048);
    }

    private static ImageAttachment png() {
        return ImageAttachment.of("print-erro.png", "image/png",
                Base64.getEncoder().encodeToString(PNG_HEADER));
    }

    @Test
    void shouldRouteImageMessageToVisionModelAndPersistOnlyNote() {
        var result = sendInteractor("modelo-visao-configurado").execute(new SendMessageCommand(
                alice, conversation.id(), "O que esse print mostra?", null,
                AssistantMode.DEFAULT, List.of(png())));

        assertThat(gateway.lastRequest.modelId()).isEqualTo("modelo-visao-configurado");
        PromptMessage latest = gateway.lastRequest.messages().get(gateway.lastRequest.messages().size() - 1);
        assertThat(latest.role()).isEqualTo(ChatRole.USER);
        assertThat(latest.images()).hasSize(1);
        assertThat(latest.images().get(0).dataUri())
                .startsWith("data:image/png;base64,")
                .contains(Base64.getEncoder().encodeToString(PNG_HEADER));

        assertThat(result.userMessage().content())
                .isEqualTo("O que esse print mostra?\n\n[imagem: print-erro.png]")
                .doesNotContain(Base64.getEncoder().encodeToString(PNG_HEADER));
        assertThat(result.generation().modelId()).isEqualTo("modelo-visao-configurado");
        assertThat(usageRecords).hasSize(1);
        assertThat(usageRecords.get(0).modelId()).isEqualTo("modelo-visao-configurado");
        assertThat(permitsAcquired).isEqualTo(1);
    }

    @Test
    void shouldKeepTextOnlyPathOnConversationModelWithoutImages() {
        var result = sendInteractor("modelo-visao-configurado").execute(
                new SendMessageCommand(alice, conversation.id(), "Oi, tudo bem?"));

        assertThat(gateway.lastRequest.modelId()).isEqualTo("z-ai/glm-5.3-flash");
        assertThat(gateway.lastRequest.messages())
                .allSatisfy(message -> assertThat(message.images()).isEmpty());
        assertThat(result.userMessage().content()).isEqualTo("Oi, tudo bem?");
        assertThat(result.generation().modelId()).isEqualTo("z-ai/glm-5.3-flash");
    }

    @Test
    void historyAfterImageMessageShouldNotResendBase64OrBreakNextTurn() {
        sendInteractor("").execute(new SendMessageCommand(
                alice, conversation.id(), "Olha o print", null,
                AssistantMode.DEFAULT, List.of(png())));
        // Modelo de visao em branco cai no padrao documentado.
        assertThat(gateway.lastRequest.modelId()).isEqualTo("qwen/qwen3.5-9b");

        sendInteractor("").execute(new SendMessageCommand(alice, conversation.id(), "E agora?"));
        assertThat(gateway.lastRequest.modelId()).isEqualTo("z-ai/glm-5.3-flash");
        assertThat(gateway.lastRequest.messages())
                .allSatisfy(message -> {
                    assertThat(message.images()).isEmpty();
                    assertThat(message.content())
                            .doesNotContain(Base64.getEncoder().encodeToString(PNG_HEADER));
                });
        assertThat(gateway.lastRequest.messages())
                .anySatisfy(message -> assertThat(message.content()).contains("[imagem: print-erro.png]"));
    }

    @Test
    void streamShouldRouteToDefaultVisionModelAndReportProviderErrorHonestly() {
        List<GenerationStreamEvent> events = new ArrayList<>();
        streamInteractor().execute(new StreamMessageCommand(
                alice, conversation.id(), "Descreve a imagem", null,
                AssistantMode.DEFAULT, List.of(png())), events::add);

        assertThat(gateway.lastRequest.modelId()).isEqualTo("qwen/qwen3.5-9b");
        assertThat(events).anyMatch(event -> "generation.completed".equals(event.type()));
        assertThat(messageStore.messages.get(0).content())
                .isEqualTo("Descreve a imagem\n\n[imagem: print-erro.png]");

        gateway.nextError = new ModelProviderException(ProviderFailureKind.BAD_RESPONSE,
                "Provedor de IA recusou a requisicao (HTTP 400).");
        List<GenerationStreamEvent> failedEvents = new ArrayList<>();
        streamInteractor().execute(new StreamMessageCommand(
                alice, conversation.id(), "De novo", null,
                AssistantMode.DEFAULT, List.of(png())), failedEvents::add);
        assertThat(failedEvents).anySatisfy(event -> {
            assertThat(event.type()).isEqualTo("generation.failed");
            assertThat(event.errorCode()).isEqualTo("BAD_GATEWAY");
            assertThat(event.errorMessage()).contains("HTTP 400");
        });
    }

    private static final class CapturingGateway implements ModelGatewayPort {
        private GenerationRequest lastRequest;
        private ModelProviderException nextError;

        @Override
        public ModelCompletionResult complete(GenerationRequest request) {
            lastRequest = request;
            if (nextError != null) {
                throw nextError;
            }
            return new ModelCompletionResult("Resposta", request.modelId(), "stop",
                    new TokenUsage(10, 5, 15));
        }

        @Override
        public ModelCompletionResult stream(
                GenerationRequest request, Consumer<GenerationChunk> onChunk, BooleanSupplier cancelled) {
            lastRequest = request;
            if (nextError != null) {
                throw nextError;
            }
            onChunk.accept(new GenerationChunk("Resposta", "stop", new TokenUsage(10, 5, 15)));
            return new ModelCompletionResult("Resposta", request.modelId(), "stop",
                    new TokenUsage(10, 5, 15));
        }

        @Override
        public List<String> listAvailableModels() {
            return List.of("z-ai/glm-5.3-flash", "qwen/qwen3.5-9b");
        }
    }

    private static final class InMemoryConversationStore implements ConversationStorePort {
        private final Map<ConversationId, Conversation> map = new HashMap<>();

        @Override
        public Conversation save(Conversation conversation) {
            map.put(conversation.id(), conversation);
            return conversation;
        }

        @Override
        public Optional<Conversation> findByIdAndOwner(ConversationId id, UserId ownerUserId) {
            return Optional.ofNullable(map.get(id))
                    .filter(c -> c.ownerUserId().equals(ownerUserId));
        }

        @Override
        public List<Conversation> findPageByOwner(UserId ownerUserId, int page, int size) {
            return List.copyOf(map.values());
        }

        @Override
        public long countByOwner(UserId ownerUserId) {
            return map.size();
        }
    }

    private static final class InMemoryMessageStore implements MessageStorePort {
        private final List<ChatMessage> messages = new ArrayList<>();

        @Override
        public ChatMessage save(ChatMessage message) {
            messages.add(message);
            return message;
        }

        @Override
        public List<ChatMessage> findByConversationOrderBySequenceAsc(ConversationId conversationId) {
            return messages.stream()
                    .filter(m -> m.conversationId().equals(conversationId))
                    .sorted(Comparator.comparingInt(ChatMessage::sequenceNum))
                    .toList();
        }

        @Override
        public int nextSequenceNumber(ConversationId conversationId) {
            return (int) messages.stream()
                    .filter(m -> m.conversationId().equals(conversationId)).count() + 1;
        }
    }

    private static final class InMemoryGenerationStore implements GenerationStorePort {
        private final Map<UUID, Generation> map = new HashMap<>();

        @Override
        public Generation save(Generation generation) {
            map.put(generation.id(), generation);
            return generation;
        }

        @Override
        public Optional<Generation> findByIdAndConversationAndOwner(
                UUID generationId, ConversationId conversationId, UserId ownerUserId) {
            return Optional.ofNullable(map.get(generationId));
        }

        @Override
        public List<Generation> findByConversationOrderByCreatedAtDesc(ConversationId conversationId) {
            return List.copyOf(map.values());
        }
    }

    private static final class InMemoryActiveRegistry implements ActiveGenerationRegistryPort {
        private final Map<UUID, AtomicBoolean> active = new HashMap<>();

        @Override
        public void register(UUID generationId) {
            active.put(generationId, new AtomicBoolean(false));
        }

        @Override
        public boolean requestCancel(UUID generationId) {
            AtomicBoolean flag = active.get(generationId);
            if (flag == null) {
                return false;
            }
            flag.set(true);
            return true;
        }

        @Override
        public boolean isCancelled(UUID generationId) {
            AtomicBoolean flag = active.get(generationId);
            return flag != null && flag.get();
        }

        @Override
        public void unregister(UUID generationId) {
            active.remove(generationId);
        }
    }
}
