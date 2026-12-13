package io.github.jvpgjava.creatingj.project.domain;

import java.util.Comparator;
import java.util.List;

public final class ProjectRuleContextFormatter {

    public static final int DEFAULT_MAX_CONTEXT_CHARS = 5_000;

    private ProjectRuleContextFormatter() {
    }

    public static String formatForPrompt(String projectName, List<ProjectRule> rules, int maxChars) {
        if (rules == null || rules.isEmpty()) {
            return "";
        }
        int budget = maxChars <= 0 ? DEFAULT_MAX_CONTEXT_CHARS : maxChars;
        List<ProjectRule> active = rules.stream()
                .filter(ProjectRule::enabled)
                .sorted(Comparator.comparingInt(ProjectRule::priority)
                        .thenComparing(r -> r.category().ordinal())
                        .thenComparing(ProjectRule::title))
                .toList();
        if (active.isEmpty()) {
            return "";
        }

        String safeName = (projectName == null || projectName.isBlank()) ? "Projeto Ativo" : projectName.trim();
        StringBuilder out = new StringBuilder();
        out.append("# Constituicao, Regras de Negocio e Padroes do Projeto (").append(safeName).append(")\n");
        out.append("Cumpra rigorosamente as invariantes e padroes abaixo ao projetar, revisar ou gerar codigo ");
        out.append("(sem jamais violar as regras de seguranca do CreatingJ):\n");

        for (ProjectRule rule : active) {
            String line = "- [" + rule.category().label() + "] " + rule.title() + ": " + rule.content() + "\n";
            if (out.length() + line.length() > budget) {
                break;
            }
            out.append(line);
        }
        return out.toString().trim();
    }
}
