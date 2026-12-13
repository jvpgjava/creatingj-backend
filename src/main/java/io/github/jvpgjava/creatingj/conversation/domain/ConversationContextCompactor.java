package io.github.jvpgjava.creatingj.conversation.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ConversationContextCompactor {

    public static final int DEFAULT_MAX_SUMMARY_CHARS = 2_000;
    private static final int MAX_POINT_CHARS = 180;
    private static final Pattern FILE_OR_ROUTE_PATTERN = Pattern.compile(
            "([A-Za-z0-9_/-]+\\.(?:java|kt|ts|tsx|js|py|rs|go|cs|sql|md|yml|yaml|json)"
                    + "|/api/[A-Za-z0-9_/{}-]+)"
    );

    private ConversationContextCompactor() {
    }

    /**
     * Produces a deterministic, zero-LLM-cost rolling summary of older messages that fell outside
     * the active sliding window so early business rules, decisions, and file references are preserved.
     */
    public static String summarizeOlderMessages(List<ChatMessage> olderMessages, int maxChars) {
        if (olderMessages == null || olderMessages.isEmpty()) {
            return "";
        }
        int budget = maxChars <= 0 ? DEFAULT_MAX_SUMMARY_CHARS : maxChars;
        Set<String> referencedArtifacts = new LinkedHashSet<>();
        List<String> keyPoints = new ArrayList<>();

        for (ChatMessage msg : olderMessages) {
            if (msg == null || msg.content() == null || msg.content().isBlank()) {
                continue;
            }
            Matcher m = FILE_OR_ROUTE_PATTERN.matcher(msg.content());
            while (m.find() && referencedArtifacts.size() < 12) {
                referencedArtifacts.add(m.group(1));
            }
            if (msg.role() == MessageRole.USER) {
                String clean = msg.content().replaceAll("\\s+", " ").trim();
                String clipped = clean.length() > MAX_POINT_CHARS
                        ? clean.substring(0, MAX_POINT_CHARS - 3) + "..."
                        : clean;
                keyPoints.add("- Usuario: " + clipped);
            }
        }

        if (keyPoints.isEmpty() && referencedArtifacts.isEmpty()) {
            return "";
        }

        StringBuilder out = new StringBuilder();
        out.append("# Resumo Compactado das Mensagens Anteriores da Conversa (")
                .append(olderMessages.size())
                .append(" mensagem(ns) anteriores)\n");
        if (!referencedArtifacts.isEmpty()) {
            out.append("Arquivos/rotas citados anteriormente: ")
                    .append(String.join(", ", referencedArtifacts))
                    .append("\n");
        }
        for (String point : keyPoints) {
            if (out.length() + point.length() + 1 > budget) {
                break;
            }
            out.append(point).append('\n');
        }
        return out.toString().trim();
    }
}
