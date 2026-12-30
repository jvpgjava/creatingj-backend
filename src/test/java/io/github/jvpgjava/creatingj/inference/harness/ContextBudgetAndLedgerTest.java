package io.github.jvpgjava.creatingj.inference.harness;

import io.github.jvpgjava.creatingj.inference.adapter.out.persistence.InMemoryProviderQuotaLedgerAdapter;
import io.github.jvpgjava.creatingj.inference.domain.ChatRole;
import io.github.jvpgjava.creatingj.inference.domain.ContextBudgetPolicy;
import io.github.jvpgjava.creatingj.inference.domain.PromptMessage;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ContextBudgetAndLedgerTest {

    private static ProviderModelDescriptor smallContext() {
        return ProviderModelDescriptor.builder(ProviderId.CLOUDFLARE, "modelo-pequeno")
                .contextWindowTokens(2_048).maxOutputTokens(512).build();
    }

    @Test
    void fitsWhenPromptWithinBudget() {
        var messages = List.of(
                new PromptMessage(ChatRole.SYSTEM, "Seja breve"),
                new PromptMessage(ChatRole.USER, "Oi"));
        assertThat(ContextBudgetPolicy.fits(smallContext(), messages, 512)).isTrue();
        assertThat(ContextBudgetPolicy.trimToFit(smallContext(), messages, 512))
                .contains(messages);
    }

    @Test
    void trimsOldestMiddleMessagesKeepingSystemAndCurrent() {
        String filler = "x".repeat(2_000);
        var messages = List.of(
                new PromptMessage(ChatRole.SYSTEM, "Regras do sistema"),
                new PromptMessage(ChatRole.USER, "antiga 1 " + filler),
                new PromptMessage(ChatRole.ASSISTANT, "antiga 2 " + filler),
                new PromptMessage(ChatRole.USER, "recente " + filler),
                new PromptMessage(ChatRole.USER, "pergunta atual"));

        var fitted = ContextBudgetPolicy.trimToFit(smallContext(), messages, 512);

        assertThat(fitted).isPresent();
        assertThat(fitted.get().get(0).content()).isEqualTo("Regras do sistema");
        assertThat(fitted.get().get(fitted.get().size() - 1).content())
                .isEqualTo("pergunta atual");
        assertThat(ContextBudgetPolicy.estimatePromptTokens(fitted.get()))
                .isLessThanOrEqualTo(ContextBudgetPolicy.promptBudgetTokens(smallContext(), 512));
    }

    @Test
    void ineligibleWhenEvenEssentialMessagesDoNotFit() {
        var messages = List.of(
                new PromptMessage(ChatRole.SYSTEM, "s".repeat(20_000)),
                new PromptMessage(ChatRole.USER, "pergunta"));
        assertThat(ContextBudgetPolicy.trimToFit(smallContext(), messages, 512)).isEmpty();
    }

    @Test
    void largerContextProviderKeepsFullHistory() {
        String filler = "x".repeat(2_000);
        var messages = List.of(
                new PromptMessage(ChatRole.SYSTEM, "Regras"),
                new PromptMessage(ChatRole.USER, filler),
                new PromptMessage(ChatRole.USER, "atual"));
        var big = ProviderModelDescriptor.builder(ProviderId.GEMINI, "gemini-2.5-flash")
                .contextWindowTokens(1_000_000).build();
        assertThat(ContextBudgetPolicy.trimToFit(big, messages, 4096)).contains(messages);
    }

    @Test
    void ledgerAccumulatesAttemptsTokensAndFailuresPerDay() {
        var ledger = new InMemoryProviderQuotaLedgerAdapter();
        var descriptor = ProviderModelDescriptor.builder(ProviderId.GROQ, "llama").build();
        LocalDate day = LocalDate.of(2026, 12, 29);
        Instant now = Instant.parse("2026-12-29T12:00:00Z");

        ledger.recordAttempt(descriptor, day, now);
        ledger.recordOutcome(descriptor, day, new TokenUsage(100, 50, 150), true, now);
        ledger.recordAttempt(descriptor, day, now);
        ledger.recordOutcome(descriptor, day, TokenUsage.empty(), false, now);
        ledger.recordAttempt(descriptor, day.plusDays(1), now);

        var usage = ledger.usageForDay(day).get("groq:llama");
        assertThat(usage.requests()).isEqualTo(2);
        assertThat(usage.promptTokens()).isEqualTo(100);
        assertThat(usage.completionTokens()).isEqualTo(50);
        assertThat(usage.totalTokens()).isEqualTo(150);
        assertThat(usage.failures()).isEqualTo(1);
        assertThat(ledger.usageForDay(day.plusDays(1)).get("groq:llama").requests())
                .isEqualTo(1);
    }
}
