package io.github.jvpgjava.creatingj.conversation.application.usecase;

import io.github.jvpgjava.creatingj.common.domain.StandaloneQueryBuilder;
import io.github.jvpgjava.creatingj.conversation.domain.ChatMessage;
import io.github.jvpgjava.creatingj.conversation.domain.MessageRole;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.knowledge.application.port.in.SearchProjectKnowledgeUseCase;
import io.github.jvpgjava.creatingj.knowledge.domain.KnowledgeSearchMatch;
import io.github.jvpgjava.creatingj.knowledge.domain.MultiQueryRagDecomposer;
import io.github.jvpgjava.creatingj.knowledge.domain.RagContextFormatter;
import io.github.jvpgjava.creatingj.project.application.port.in.LoadProjectRulesContextUseCase;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;

import java.util.ArrayList;
import java.util.List;

final class ChatProjectContextResolver {

    private static final int CHAT_RAG_TOP_K = 5;

    private ChatProjectContextResolver() {
    }

    static ResolvedProjectContext resolve(
            UserId actorUserId,
            ProjectId projectId,
            String latestUserMessage,
            List<ChatMessage> history,
            SearchProjectKnowledgeUseCase searchKnowledge,
            LoadProjectRulesContextUseCase projectRules
    ) {
        if (actorUserId == null || projectId == null) {
            return ResolvedProjectContext.EMPTY;
        }
        String rulesContext = projectRules == null
                ? ""
                : projectRules.formatActiveRules(actorUserId, projectId);

        String ragContext = "";
        if (searchKnowledge != null && latestUserMessage != null && !latestUserMessage.isBlank()) {
            String effectiveQuery = buildEffectiveQuery(latestUserMessage, history);
            List<String> subQueries = MultiQueryRagDecomposer.decompose(effectiveQuery);
            List<List<KnowledgeSearchMatch>> perQuery = new ArrayList<>(subQueries.size());
            for (String sub : subQueries) {
                perQuery.add(searchKnowledge.execute(new SearchProjectKnowledgeUseCase.Query(
                        actorUserId,
                        projectId,
                        sub,
                        CHAT_RAG_TOP_K,
                        0.0
                )).matches());
            }
            List<KnowledgeSearchMatch> fused = MultiQueryRagDecomposer.fuseMultiQueryResults(perQuery, CHAT_RAG_TOP_K);
            if (!fused.isEmpty()) {
                ragContext = RagContextFormatter.formatUntrustedContext(
                        effectiveQuery,
                        fused,
                        RagContextFormatter.DEFAULT_MAX_CONTEXT_CHARS
                );
            }
        }
        return new ResolvedProjectContext(rulesContext, ragContext);
    }

    private static String buildEffectiveQuery(String latestUserMessage, List<ChatMessage> history) {
        if (history == null || history.size() < 2
                || !StandaloneQueryBuilder.needsContextExpansion(latestUserMessage)) {
            return latestUserMessage;
        }
        List<String> priorUsers = new ArrayList<>();
        for (int i = 0; i < history.size() - 1; i++) {
            ChatMessage m = history.get(i);
            if (m.role() == MessageRole.USER) {
                priorUsers.add(m.content());
            }
        }
        if (priorUsers.isEmpty()) {
            return latestUserMessage;
        }
        return StandaloneQueryBuilder.buildStandaloneQuery(latestUserMessage, priorUsers);
    }

    record ResolvedProjectContext(String rulesContext, String ragContext) {
        static final ResolvedProjectContext EMPTY = new ResolvedProjectContext("", "");
    }
}
