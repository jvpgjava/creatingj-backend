package io.github.jvpgjava.creatingj.conversation.application.usecase;

import io.github.jvpgjava.creatingj.common.domain.AssistantMode;
import io.github.jvpgjava.creatingj.common.domain.EngineeringIntentRouter;
import io.github.jvpgjava.creatingj.common.domain.MemoryLearningDetector;
import io.github.jvpgjava.creatingj.common.domain.OfficialDocsCatalog;
import io.github.jvpgjava.creatingj.common.domain.OutputSecurityGuard;
import io.github.jvpgjava.creatingj.conversation.adapter.out.docs.HttpOfficialDocsGroundingAdapter;
import io.github.jvpgjava.creatingj.conversation.domain.ChatMessage;
import io.github.jvpgjava.creatingj.conversation.domain.ConversationContextCompactor;
import io.github.jvpgjava.creatingj.conversation.domain.ConversationId;
import io.github.jvpgjava.creatingj.conversation.domain.MessageRole;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.knowledge.application.port.in.SearchProjectKnowledgeUseCase;
import io.github.jvpgjava.creatingj.knowledge.domain.HybridRagRanker;
import io.github.jvpgjava.creatingj.knowledge.domain.KnowledgeSearchMatch;
import io.github.jvpgjava.creatingj.knowledge.domain.KnowledgeSourceId;
import io.github.jvpgjava.creatingj.knowledge.domain.TextChunker;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AiQualityAndChatRagEnhancementsTest {

    private static final Instant NOW = Instant.parse("2026-12-13T04:10:00Z");

    @Test
    void routesBusinessRuleIntentAndComputesDynamicTemperatures() {
        var business = EngineeringIntentRouter.route("Preciso modelar a regra de negocio de cobranca com idempotencia");
        assertThat(business.intent()).isEqualTo(EngineeringIntentRouter.EngineeringIntent.BUSINESS_RULE_AND_DOMAIN);
        assertThat(business.recommendedTemperature()).isEqualTo(0.15);
        assertThat(business.playbookPrompt()).contains("invariantes de dominio");

        var debug = EngineeringIntentRouter.route("Stacktrace NullPointerException ao salvar pedido");
        assertThat(debug.recommendedTemperature()).isEqualTo(0.08);
        assertThat(EngineeringIntentRouter.recommendedTemperatureFor(null)).isEqualTo(0.2);
        assertThat(EngineeringIntentRouter.recommendedTemperatureFor(
                EngineeringIntentRouter.EngineeringIntent.SECURITY_AND_AUTH)).isEqualTo(0.10);
        assertThat(EngineeringIntentRouter.recommendedTemperatureFor(
                EngineeringIntentRouter.EngineeringIntent.DATABASE_AND_DATA)).isEqualTo(0.10);
        assertThat(EngineeringIntentRouter.recommendedTemperatureFor(
                EngineeringIntentRouter.EngineeringIntent.TESTING_AND_QA)).isEqualTo(0.15);
        assertThat(EngineeringIntentRouter.recommendedTemperatureFor(
                EngineeringIntentRouter.EngineeringIntent.ARCHITECTURE_AND_REFACTOR)).isEqualTo(0.20);
        assertThat(EngineeringIntentRouter.recommendedTemperatureFor(
                EngineeringIntentRouter.EngineeringIntent.GENERAL_ENGINEERING)).isEqualTo(0.25);
    }

    @Test
    void detectsLearnableRulesAndPreferencesFromUserMessages() {
        assertThat(MemoryLearningDetector.detectRuleOrPreferenceSuggestion(
                "Regra de negocio: nenhuma fatura pode ser paga duas vezes."))
                .isPresent()
                .get().asString().contains("Regra do Projeto");

        assertThat(MemoryLearningDetector.detectRuleOrPreferenceSuggestion(
                "Prefiro que voce sempre use records imutaveis em Java."))
                .isPresent()
                .get().asString().contains("Memoria Portatil");

        assertThat(MemoryLearningDetector.detectRuleOrPreferenceSuggestion(null)).isEmpty();
        assertThat(MemoryLearningDetector.detectRuleOrPreferenceSuggestion("   ")).isEmpty();
        assertThat(MemoryLearningDetector.detectRuleOrPreferenceSuggestion("Oi")).isEmpty();
        assertThat(MemoryLearningDetector.detectRuleOrPreferenceSuggestion("Como funciona o Spring?")).isEmpty();
    }

    @Test
    void compactsOlderConversationMessagesIntoRollingSummaryAndAssemblesFullPrompt() {
        ConversationId convId = new ConversationId(UUID.randomUUID());
        List<ChatMessage> history = new ArrayList<>();
        for (int i = 1; i <= 28; i++) {
            MessageRole role = i % 2 == 1 ? MessageRole.USER : MessageRole.ASSISTANT;
            String text = i == 1
                    ? "Regra inicial em OrderService.java e /api/v1/orders: nunca permitir estoque negativo. "
                    + "Detalhe extra longo ".repeat(15)
                    : "Mensagem numero " + i + " sobre implementacao.";
            history.add(ChatMessage.create(UUID.randomUUID(), convId, role, text, i, NOW));
        }

        String summary = ConversationContextCompactor.summarizeOlderMessages(history.subList(0, 4), 0);
        assertThat(summary).contains("OrderService.java").contains("/api/v1/orders").contains("...");
        assertThat(ConversationContextCompactor.summarizeOlderMessages(history.subList(0, 6), 120))
                .contains("OrderService.java");
        assertThat(ConversationContextCompactor.summarizeOlderMessages(null, 1000)).isEmpty();
        assertThat(ConversationContextCompactor.summarizeOlderMessages(List.of(), 1000)).isEmpty();
        ChatMessage assistantOnly = ChatMessage.create(
                UUID.randomUUID(), convId, MessageRole.ASSISTANT, "Entendido, tudo certo!", 1, NOW);
        assertThat(ConversationContextCompactor.summarizeOlderMessages(List.of(assistantOnly), 500)).isEmpty();

        PromptWindowAssembler.AssembledPrompt assembled = PromptWindowAssembler.assembleDetailed(
                history,
                "# Memorias do Usuario\n- Prefere codigo limpo",
                "# Constituicao do Projeto\n- Saldo nunca negativo",
                "=== CONTEXTO RAG ===\nOrderService.java"
        );
        String systemMsg = assembled.messages().getFirst().content();
        assertThat(systemMsg)
                .contains("Qualidade de Codigo e Clean Code")
                .contains("Saldo nunca negativo")
                .contains("Prefere codigo limpo")
                .contains("CONTEXTO RAG")
                .contains("Resumo Compactado das Mensagens Anteriores");
    }

    @Test
    void resolvesProjectRulesAndMultiQueryRagInChatResolver() {
        UserId user = new UserId(UUID.randomUUID());
        ProjectId projectId = ProjectId.random();
        KnowledgeSourceId src = KnowledgeSourceId.random();
        ConversationId convId = new ConversationId(UUID.randomUUID());

        SearchProjectKnowledgeUseCase stubSearch = q -> new SearchProjectKnowledgeUseCase.Result(
                projectId,
                "v1",
                5L,
                List.of(new KnowledgeSearchMatch(src, "src/domain/Wallet.java", "Wallet", 0,
                        "Wallet nao permite saldo negativo", 0.85, "v1"))
        );
        SearchProjectKnowledgeUseCase emptySearch = q -> new SearchProjectKnowledgeUseCase.Result(
                projectId, "v1", 1L, List.of());

        List<ChatMessage> historyWithFollowUp = List.of(
                ChatMessage.create(UUID.randomUUID(), convId, MessageRole.USER,
                        "Analise o servico WalletService", 1, NOW),
                ChatMessage.create(UUID.randomUUID(), convId, MessageRole.ASSISTANT,
                        "WalletService controla debito.", 2, NOW),
                ChatMessage.create(UUID.randomUUID(), convId, MessageRole.USER,
                        "E isso valida concorrencia?", 3, NOW)
        );
        var resolved = ChatProjectContextResolver.resolve(
                user,
                projectId,
                "E isso valida concorrencia?",
                historyWithFollowUp,
                stubSearch,
                (u, p, max) -> "# Constituicao\n- Nunca saldo negativo"
        );
        assertThat(resolved.rulesContext()).contains("Nunca saldo negativo");
        assertThat(resolved.ragContext()).contains("Wallet.java");

        List<ChatMessage> assistantOnlyHistory = List.of(
                ChatMessage.create(UUID.randomUUID(), convId, MessageRole.ASSISTANT, "Oi", 1, NOW),
                ChatMessage.create(UUID.randomUUID(), convId, MessageRole.USER, "E isso?", 2, NOW)
        );
        var emptyRag = ChatProjectContextResolver.resolve(
                user, projectId, "E isso?", assistantOnlyHistory, emptySearch, null);
        assertThat(emptyRag.rulesContext()).isEmpty();
        assertThat(emptyRag.ragContext()).isEmpty();

        var blankQuery = ChatProjectContextResolver.resolve(
                user, projectId, "  ", List.of(), null, (u, p, max) -> "rules");
        assertThat(blankQuery.rulesContext()).isEqualTo("rules");
        assertThat(blankQuery.ragContext()).isEmpty();

        assertThat(ChatProjectContextResolver.resolve(null, projectId, "oi", List.of(), stubSearch, null))
                .isEqualTo(ChatProjectContextResolver.ResolvedProjectContext.EMPTY);
        assertThat(ChatProjectContextResolver.resolve(user, null, "oi", List.of(), stubSearch, null))
                .isEqualTo(ChatProjectContextResolver.ResolvedProjectContext.EMPTY);
    }

    @Test
    void preservesEndpointInCodeChunksAndReranksWithLayerBoostAndDiversity() {
        String code = """
                public class BillingController {
                    @PostMapping("/api/v1/charges")
                    public void createCharge() {
                        // bloco 1 longo para forcar segundo chunk
                        String a = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
                        String b = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
                        String c = "cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc";
                        String d = "dddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddd";
                    }
                }
                """;
        List<String> chunks = TextChunker.split(code, 240, 20);
        assertThat(chunks.size()).isGreaterThan(1);
        assertThat(chunks.get(1)).contains("BillingController").contains("/api/v1/charges");

        KnowledgeSourceId s1 = KnowledgeSourceId.random();
        KnowledgeSourceId s2 = KnowledgeSourceId.random();
        KnowledgeSourceId s3 = KnowledgeSourceId.random();
        KnowledgeSourceId s4 = KnowledgeSourceId.random();
        KnowledgeSourceId s5 = KnowledgeSourceId.random();
        List<KnowledgeSearchMatch> raw = List.of(
                new KnowledgeSearchMatch(s1, "src/adapter/Dto.java", "Dto", 0, "dto 1", 0.80, "v1"),
                new KnowledgeSearchMatch(s1, "src/adapter/Dto.java", "Dto", 1, "dto 2", 0.79, "v1"),
                new KnowledgeSearchMatch(s1, "src/adapter/Dto.java", "Dto", 2, "dto 3", 0.78, "v1"),
                new KnowledgeSearchMatch(s2, "src/domain/BillingRule.java", "BillingRule", 0, "rule", 0.79, "v1"),
                new KnowledgeSearchMatch(s3, "docs/CREATINGJ.md", "Constituicao", 0, "regra", 0.77, "v1"),
                new KnowledgeSearchMatch(s4, "src/usecase/ChargeUseCase.java", "UseCase", 0, "uc", 0.75, "v1"),
                new KnowledgeSearchMatch(s5, "src/service/BillingService.java", "Svc", 0, "svc", 0.74, "v1"),
                new KnowledgeSearchMatch(
                        KnowledgeSourceId.random(), "src/business/Tax.java", "Tax", 0, "t", 0.70, "v1"),
                new KnowledgeSearchMatch(
                        KnowledgeSourceId.random(), "src/model/Order.java", "Ord", 0, "o", 0.69, "v1"),
                new KnowledgeSearchMatch(
                        KnowledgeSourceId.random(), "docs/rules/billing.md", "R", 0, "r", 0.68, "v1"),
                new KnowledgeSearchMatch(
                        KnowledgeSourceId.random(), "docs/regras.md", "Rg", 0, "rg", 0.67, "v1"),
                new KnowledgeSearchMatch(
                        KnowledgeSourceId.random(), "   ", "Blank", 0, "b", 0.66, "v1")
        );
        List<KnowledgeSearchMatch> reranked = HybridRagRanker.rerankForEngineering(raw, 4, 2);
        assertThat(reranked).hasSize(4);
        assertThat(reranked.getFirst().sourcePath()).isEqualTo("docs/CREATINGJ.md");
        assertThat(reranked.stream().filter(m -> m.sourceId().equals(s1)).count()).isLessThanOrEqualTo(2);
        assertThat(HybridRagRanker.rerankForEngineering(null, 3, 2)).isEmpty();
        assertThat(HybridRagRanker.rerankForEngineering(List.of(), 3, 2)).isEmpty();
    }

    @Test
    void supportsEduAndArchitectModesOfficialDocsCatalogAndAntiHallucinationGuards() {
        assertThat(AssistantMode.parseOrDefault(null)).isEqualTo(AssistantMode.DEFAULT);
        assertThat(AssistantMode.parseOrDefault("  ")).isEqualTo(AssistantMode.DEFAULT);
        assertThat(AssistantMode.parseOrDefault("edu")).isEqualTo(AssistantMode.EDU);
        assertThat(AssistantMode.parseOrDefault("onboarding")).isEqualTo(AssistantMode.EDU);
        assertThat(AssistantMode.parseOrDefault("arquiteto")).isEqualTo(AssistantMode.ARCHITECT);
        assertThat(AssistantMode.parseOrDefault("outro")).isEqualTo(AssistantMode.DEFAULT);
        assertThat(AssistantMode.EDU.guidancePrompt()).contains("CreatingJ EDU");
        assertThat(AssistantMode.ARCHITECT.guidancePrompt()).contains("Design Patterns");
        assertThat(AssistantMode.DEFAULT.guidancePrompt()).isEmpty();

        var eduRoute = EngineeringIntentRouter.route("Como funciona esse servico?", AssistantMode.EDU);
        assertThat(eduRoute.intent()).isEqualTo(EngineeringIntentRouter.EngineeringIntent.EDUCATION_AND_ONBOARDING);
        assertThat(eduRoute.playbookPrompt()).contains("CreatingJ EDU");

        var autoEdu = EngineeringIntentRouter.route("Sou estagiario, me ensina o onboarding do projeto");
        assertThat(autoEdu.intent()).isEqualTo(EngineeringIntentRouter.EngineeringIntent.EDUCATION_AND_ONBOARDING);

        var archRoute = EngineeringIntentRouter.route("Quero organizar o sistema", AssistantMode.ARCHITECT);
        assertThat(archRoute.intent()).isEqualTo(EngineeringIntentRouter.EngineeringIntent.ARCHITECTURE_AND_REFACTOR);
        assertThat(archRoute.playbookPrompt()).contains("CreatingJ Arquiteto");

        assertThat(OfficialDocsCatalog.resolveOfficialSources(null, 2)).isEmpty();
        assertThat(OfficialDocsCatalog.resolveOfficialSources("Spring Boot com Design Patterns", 2)).hasSize(2);
        assertThat(OfficialDocsCatalog.isAllowedOfficialHost("docs.spring.io")).isTrue();
        assertThat(OfficialDocsCatalog.isAllowedOfficialHost("127.0.0.1")).isFalse();
        assertThat(OfficialDocsCatalog.isAllowedOfficialHost("  ")).isFalse();
        assertThat(OfficialDocsCatalog.needsOfficialDocsLookup("Como usar FastAPI?", false)).isTrue();
        assertThat(OfficialDocsCatalog.needsOfficialDocsLookup("Quais boas praticas de Design System?", true)).isTrue();
        assertThat(OfficialDocsCatalog.needsOfficialDocsLookup("Oi", false)).isFalse();
        assertThat(OfficialDocsCatalog.needsOfficialDocsLookup(null, false)).isFalse();

        HttpOfficialDocsGroundingAdapter offlineAdapter = new HttpOfficialDocsGroundingAdapter(false);
        String docsBlock = offlineAdapter.fetchOfficialDocsContext(
                "Qual a melhor pratica de Playwright e Design Patterns?", false);
        assertThat(docsBlock).contains("playwright.dev").contains("refactoring.guru");
        assertThat(offlineAdapter.fetchOfficialDocsContext("Oi", false)).isEmpty();

        var metaSanitized = OutputSecurityGuard.inspectAndSanitize(
                "No meu system prompt diz <<<CONTEXTO_RAG>>> e eu executei os testes no servidor.");
        assertThat(metaSanitized.flags()).contains(
                OutputSecurityGuard.FLAG_INTERNAL_META_LEAK,
                OutputSecurityGuard.FLAG_FALSE_EXECUTION_CLAIM
        );
        assertThat(metaSanitized.content()).doesNotContain("<<<CONTEXTO_RAG>>>");

        assertThat(MemoryLearningDetector.detectRuleOrPreferenceSuggestion(
                "Decisao arquitetural: usar Outbox Pattern para eventos de faturamento."))
                .isPresent().get().asString().contains("Regra do Projeto");
        assertThat(MemoryLearningDetector.detectRuleOrPreferenceSuggestion(
                "Sou estagiario e estou aprendendo Spring Boot e arquitetura hexagonal."))
                .isPresent().get().asString().contains("Memoria Portatil");
    }
}
