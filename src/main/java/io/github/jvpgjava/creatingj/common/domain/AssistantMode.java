package io.github.jvpgjava.creatingj.common.domain;

import java.util.Locale;

public enum AssistantMode {
    DEFAULT,
    EDU,
    ARCHITECT;

    public static AssistantMode parseOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT;
        }
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        return switch (norm) {
            case "edu", "education", "educacional", "onboarding", "mentor", "tutor" -> EDU;
            case "architect", "arquiteto", "architecture", "design", "patterns" -> ARCHITECT;
            default -> DEFAULT;
        };
    }

    public String guidancePrompt() {
        return switch (this) {
            case EDU -> """
                    # Modo Ativo: CreatingJ EDU (Ensino, Onboarding de Produto e Stack)
                    - Atue como mentor tecnico paciente e claro para estagiarios, novos integrantes de empresas ou \
                    desenvolvedores aprendendo o produto ou a stack atual.
                    - Quando houver contexto do projeto (RAG ou Regras do Projeto), explique primeiro COMO o produto \
                    funciona na pratica (objetivo de negocio, fluxo ponta-a-ponta, glossario e onde cada peça mora \
                    no codigo) antes de descer para detalhes de implementacao.
                    - Comece pelo essencial e avance em degraus claros, usando exemplos curtos e concretos.
                    - Em exercicios ou tarefas de aprendizado, guie o raciocinio passo a passo e explique o "porque" \
                    de cada decisao em vez de apenas jogar codigo pronto sem contexto.
                    - Encerre com 1 pergunta curta de verificacao de entendimento ou proximo passo pratico sugerido, \
                    sem virar interrogatorio, e sugira registrar pontos-chave nas Memorias Portateis quando util.
                    """;
            case ARCHITECT -> """
                    # Modo Ativo: CreatingJ Arquiteto (Arquitetura, Design Patterns e Design Systems)
                    - Antes de propor codigo, analise requisitos funcionais, nao-funcionais, limites de dominio, \
                    escalabilidade, manutenibilidade e acoplamento.
                    - Sugira arquitetura adequada ao porte real do projeto (evitando over-engineering) e indique \
                    Design Patterns (GoF, DDD, Hexagonal, Clean, CQRS, Outbox, Circuit Breaker, Strategy, Factory, \
                    Adapter, etc.) ou principios de Design System (tokens, acessibilidade WCAG, composicao) aplicaveis.
                    - Sempre apresente: (1) recomendacao principal e o PORQUE, (2) trade-offs e alternativas \
                    consideradas, (3) anti-patterns a evitar e (4) plano incremental de implementacao com codigo limpo.
                    """;
            case DEFAULT -> "";
        };
    }
}
