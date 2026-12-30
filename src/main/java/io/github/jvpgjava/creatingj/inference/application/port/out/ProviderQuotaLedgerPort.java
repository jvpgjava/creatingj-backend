package io.github.jvpgjava.creatingj.inference.application.port.out;

import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;
import io.github.jvpgjava.creatingj.inference.domain.ProviderQuotaUsage;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

/**
 * Ledger duravel de cota por provedor+modelo+dia (UTC): o roteador le o
 * consumo do dia para respeitar tetos conhecidos e o harness registra
 * cada tentativa e seu desfecho. Nenhum conteudo de prompt/resposta e
 * gravado aqui, so contadores.
 */
public interface ProviderQuotaLedgerPort {

    /** Consumo do dia por chave "provedor:modelo". */
    Map<String, ProviderQuotaUsage> usageForDay(LocalDate dayUtc);

    /** Conta a tentativa antes da chamada (reserva de cota). */
    void recordAttempt(ProviderModelDescriptor descriptor, LocalDate dayUtc, Instant now);

    /** Soma tokens (ou falha) ao desfecho da tentativa. */
    void recordOutcome(
            ProviderModelDescriptor descriptor,
            LocalDate dayUtc,
            TokenUsage usage,
            boolean success,
            Instant now
    );
}
