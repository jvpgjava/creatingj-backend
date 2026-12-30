package io.github.jvpgjava.creatingj.inference.adapter.out.persistence;

import io.github.jvpgjava.creatingj.inference.application.port.out.ProviderQuotaLedgerPort;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;
import io.github.jvpgjava.creatingj.inference.domain.ProviderQuotaUsage;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Ledger duravel de cota do pool (tabela provider_quota_ledger, V14):
 * upsert atomico por provedor+modelo+dia UTC, sem conteudo de prompt.
 */
@Repository
@ConditionalOnProperty(name = "creatingj.persistence.jdbc.enabled", havingValue = "true", matchIfMissing = true)
public class JdbcProviderQuotaLedgerAdapter implements ProviderQuotaLedgerPort {

    private final JdbcClient jdbcClient;

    public JdbcProviderQuotaLedgerAdapter(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Map<String, ProviderQuotaUsage> usageForDay(LocalDate dayUtc) {
        return jdbcClient.sql("""
                        SELECT provider_id, model_id, day_utc, requests, prompt_tokens,
                               completion_tokens, failures
                        FROM provider_quota_ledger
                        WHERE day_utc = :dayUtc
                        """)
                .param("dayUtc", dayUtc)
                .query(this::mapRow)
                .list()
                .stream()
                .collect(Collectors.toMap(ProviderQuotaUsage::key, usage -> usage));
    }

    @Override
    public void recordAttempt(ProviderModelDescriptor descriptor, LocalDate dayUtc, Instant now) {
        upsert(descriptor, dayUtc, 1, 0, 0, 0, now);
    }

    @Override
    public void recordOutcome(
            ProviderModelDescriptor descriptor,
            LocalDate dayUtc,
            TokenUsage usage,
            boolean success,
            Instant now
    ) {
        TokenUsage resolved = usage == null ? TokenUsage.empty() : usage;
        upsert(descriptor, dayUtc, 0,
                success ? resolved.promptTokens() : 0,
                success ? resolved.completionTokens() : 0,
                success ? 0 : 1,
                now);
    }

    private void upsert(
            ProviderModelDescriptor descriptor,
            LocalDate dayUtc,
            long requestsDelta,
            long promptTokensDelta,
            long completionTokensDelta,
            long failuresDelta,
            Instant now
    ) {
        jdbcClient.sql("""
                        INSERT INTO provider_quota_ledger
                            (provider_id, model_id, day_utc, requests, prompt_tokens,
                             completion_tokens, failures, last_used_at)
                        VALUES
                            (:providerId, :modelId, :dayUtc, :requests, :promptTokens,
                             :completionTokens, :failures, :lastUsedAt)
                        ON CONFLICT (provider_id, model_id, day_utc) DO UPDATE SET
                            requests = provider_quota_ledger.requests + EXCLUDED.requests,
                            prompt_tokens = provider_quota_ledger.prompt_tokens + EXCLUDED.prompt_tokens,
                            completion_tokens = provider_quota_ledger.completion_tokens
                                + EXCLUDED.completion_tokens,
                            failures = provider_quota_ledger.failures + EXCLUDED.failures,
                            last_used_at = EXCLUDED.last_used_at
                        """)
                .param("providerId", descriptor.provider().slug())
                .param("modelId", descriptor.modelId())
                .param("dayUtc", dayUtc)
                .param("requests", requestsDelta)
                .param("promptTokens", promptTokensDelta)
                .param("completionTokens", completionTokensDelta)
                .param("failures", failuresDelta)
                .param("lastUsedAt", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .update();
    }

    private ProviderQuotaUsage mapRow(ResultSet rs, int rowNum) throws SQLException {
        ProviderId provider = ProviderId.fromSlug(rs.getString("provider_id"))
                .orElse(ProviderId.TRYSTAC);
        return new ProviderQuotaUsage(
                provider,
                rs.getString("model_id"),
                rs.getObject("day_utc", LocalDate.class),
                rs.getLong("requests"),
                rs.getLong("prompt_tokens"),
                rs.getLong("completion_tokens"),
                rs.getLong("failures"));
    }
}
