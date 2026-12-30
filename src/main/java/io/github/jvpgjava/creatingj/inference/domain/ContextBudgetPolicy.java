package io.github.jvpgjava.creatingj.inference.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Orcamento de contexto por provedor: estima os tokens do prompt, confere
 * se cabe na janela do modelo reservando a saida, e quando nao cabe corta
 * as mensagens mais antigas do meio (nunca o system nem a mensagem atual)
 * para o candidato continuar viavel. Se nem system+atual couberem, o
 * candidato e inelegivel.
 */
public final class ContextBudgetPolicy {

    /** Reserva estimada por imagem anexada (visao consome tokens proprios). */
    static final int TOKENS_PER_IMAGE = 1024;
    private static final int MESSAGE_OVERHEAD_TOKENS = 4;
    private static final int SAFETY_MARGIN_TOKENS = 256;

    private ContextBudgetPolicy() {
    }

    public static int estimatePromptTokens(List<PromptMessage> messages) {
        int total = 0;
        for (PromptMessage message : messages) {
            total += MESSAGE_OVERHEAD_TOKENS
                    + TokenEstimator.estimateTokens(message.content())
                    + message.images().size() * TOKENS_PER_IMAGE;
        }
        return total;
    }

    /** Tokens disponiveis para o prompt depois de reservar a saida. */
    public static int promptBudgetTokens(ProviderModelDescriptor descriptor, int requestedMaxTokens) {
        int outputReserve = Math.min(requestedMaxTokens, descriptor.maxOutputTokens());
        return descriptor.contextWindowTokens() - outputReserve - SAFETY_MARGIN_TOKENS;
    }

    public static boolean fits(
            ProviderModelDescriptor descriptor,
            List<PromptMessage> messages,
            int requestedMaxTokens
    ) {
        return estimatePromptTokens(messages) <= promptBudgetTokens(descriptor, requestedMaxTokens);
    }

    /**
     * Mensagens ajustadas ao orcamento do candidato: as originais se ja
     * couberem, cortadas do meio se precisarem, vazio se nem o essencial
     * (system + ultima mensagem) couber.
     */
    public static Optional<List<PromptMessage>> trimToFit(
            ProviderModelDescriptor descriptor,
            List<PromptMessage> messages,
            int requestedMaxTokens
    ) {
        int budget = promptBudgetTokens(descriptor, requestedMaxTokens);
        if (budget <= 0) {
            return Optional.empty();
        }
        if (estimatePromptTokens(messages) <= budget) {
            return Optional.of(messages);
        }
        List<PromptMessage> essential = essentialMessages(messages);
        if (estimatePromptTokens(essential) > budget) {
            return Optional.empty();
        }
        List<PromptMessage> middle = new ArrayList<>(
                messages.subList(essentialHeadSize(messages), messages.size() - 1));
        List<PromptMessage> result = new ArrayList<>(essential);
        // Reinsere do mais recente para o mais antigo enquanto couber.
        for (int i = middle.size() - 1; i >= 0; i--) {
            List<PromptMessage> candidate = new ArrayList<>(result);
            candidate.add(candidate.size() - 1, middle.get(i));
            if (estimatePromptTokens(candidate) <= budget) {
                result = candidate;
            }
        }
        return Optional.of(List.copyOf(result));
    }

    /** System(s) iniciais + ultima mensagem: o minimo que nunca e cortado. */
    public static List<PromptMessage> essentialMessages(List<PromptMessage> messages) {
        int head = essentialHeadSize(messages);
        List<PromptMessage> essential = new ArrayList<>(messages.subList(0, head));
        if (messages.size() > head) {
            essential.add(messages.get(messages.size() - 1));
        }
        return List.copyOf(essential);
    }

    private static int essentialHeadSize(List<PromptMessage> messages) {
        int head = 0;
        while (head < messages.size() - 1 && messages.get(head).role() == ChatRole.SYSTEM) {
            head++;
        }
        return head;
    }
}
