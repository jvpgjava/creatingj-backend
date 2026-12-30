package io.github.jvpgjava.creatingj.bootstrap.config;

import io.github.jvpgjava.creatingj.audit.application.port.out.AuditPort;
import io.github.jvpgjava.creatingj.bootstrap.config.provider.AiProviderProperties;
import io.github.jvpgjava.creatingj.bootstrap.config.provider.ProviderPoolFactory;
import io.github.jvpgjava.creatingj.bootstrap.config.provider.ProviderPoolProperties;
import io.github.jvpgjava.creatingj.common.application.port.out.ClockPort;
import io.github.jvpgjava.creatingj.identity.application.port.out.UserStorePort;
import io.github.jvpgjava.creatingj.inference.application.port.in.EnforceQuotaAndRecordUsageUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.in.GetAdminUsageOverviewUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.in.GetOwnUsageSummaryUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.in.ListConfiguredProvidersUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.in.TestProviderUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.in.UpdateUserQuotaUseCase;
import io.github.jvpgjava.creatingj.inference.adapter.out.provider.HarnessModelGatewayAdapter;
import io.github.jvpgjava.creatingj.inference.application.port.out.ConcurrencyLimitPort;
import io.github.jvpgjava.creatingj.inference.application.port.out.InferenceMetricsPort;
import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.inference.application.port.out.ProviderPoolPort;
import io.github.jvpgjava.creatingj.inference.application.port.out.ProviderQuotaLedgerPort;
import io.github.jvpgjava.creatingj.inference.domain.ProviderCircuitBreaker;
import io.github.jvpgjava.creatingj.inference.application.port.out.UsageRecordStorePort;
import io.github.jvpgjava.creatingj.inference.application.port.out.UserQuotaStorePort;
import io.github.jvpgjava.creatingj.inference.application.usecase.EnforceQuotaAndRecordUsageInteractor;
import io.github.jvpgjava.creatingj.inference.application.usecase.GetAdminUsageOverviewInteractor;
import io.github.jvpgjava.creatingj.inference.application.usecase.GetOwnUsageSummaryInteractor;
import io.github.jvpgjava.creatingj.inference.application.usecase.ListConfiguredProvidersInteractor;
import io.github.jvpgjava.creatingj.inference.application.usecase.TestProviderInteractor;
import io.github.jvpgjava.creatingj.inference.application.usecase.UpdateUserQuotaInteractor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

@Configuration
public class InferenceBeansConfig {

    /**
     * Harness de provedores: pool montado so do env do servidor
     * (/etc/creatingj/backend.env em producao). Sem nenhuma chave
     * opcional, funciona so com o TryStac de sempre.
     */
    @Bean
    public HarnessModelGatewayAdapter modelGatewayPort(
            AiProviderProperties aiProperties,
            ProviderPoolProperties poolProperties,
            ProviderQuotaLedgerPort quotaLedger,
            ClockPort clockPort,
            ObjectMapper objectMapper,
            @Value("${creatingj.provider.ai.connect-timeout:10s}") Duration connectTimeout,
            @Value("${creatingj.provider.ai.request-timeout:60s}") Duration requestTimeout,
            @Value("${creatingj.provider.harness.circuit-failure-threshold:3}") int circuitThreshold,
            @Value("${creatingj.provider.harness.circuit-cooldown:60s}") Duration circuitCooldown
    ) {
        return new HarnessModelGatewayAdapter(
                ProviderPoolFactory.buildEndpoints(
                        aiProperties, poolProperties, objectMapper, connectTimeout, requestTimeout),
                quotaLedger,
                new ProviderCircuitBreaker(circuitThreshold, circuitCooldown),
                clockPort);
    }

    @Bean
    public EnforceQuotaAndRecordUsageUseCase enforceQuotaAndRecordUsageUseCase(
            UserQuotaStorePort quotaStore,
            UsageRecordStorePort usageStore,
            ConcurrencyLimitPort concurrencyLimiter,
            InferenceMetricsPort metrics,
            AuditPort auditPort,
            ClockPort clockPort,
            @Value("${creatingj.quota.default-daily-tokens:10000000}") long defaultDailyTokenLimit,
            @Value("${creatingj.quota.default-daily-requests:500}") int defaultDailyRequestLimit,
            @Value("${creatingj.quota.default-max-concurrent:4}") int defaultMaxConcurrent
    ) {
        return new EnforceQuotaAndRecordUsageInteractor(
                quotaStore, usageStore, concurrencyLimiter, metrics, auditPort, clockPort,
                defaultDailyTokenLimit, defaultDailyRequestLimit, defaultMaxConcurrent);
    }

    @Bean
    public GetOwnUsageSummaryUseCase getOwnUsageSummaryUseCase(
            UserQuotaStorePort quotaStore,
            UsageRecordStorePort usageStore,
            ClockPort clockPort,
            @Value("${creatingj.quota.default-daily-tokens:10000000}") long defaultDailyTokenLimit,
            @Value("${creatingj.quota.default-daily-requests:500}") int defaultDailyRequestLimit,
            @Value("${creatingj.quota.default-max-concurrent:4}") int defaultMaxConcurrent
    ) {
        return new GetOwnUsageSummaryInteractor(
                quotaStore, usageStore, clockPort,
                defaultDailyTokenLimit, defaultDailyRequestLimit, defaultMaxConcurrent);
    }

    @Bean
    public GetAdminUsageOverviewUseCase getAdminUsageOverviewUseCase(
            UserStorePort userStore,
            UsageRecordStorePort usageStore,
            ClockPort clockPort
    ) {
        return new GetAdminUsageOverviewInteractor(userStore, usageStore, clockPort);
    }

    @Bean
    public ListConfiguredProvidersUseCase listConfiguredProvidersUseCase(
            UserStorePort userStore,
            ProviderPoolPort providerPool
    ) {
        return new ListConfiguredProvidersInteractor(userStore, providerPool);
    }

    @Bean
    public TestProviderUseCase testProviderUseCase(
            UserStorePort userStore,
            ProviderPoolPort providerPool
    ) {
        return new TestProviderInteractor(userStore, providerPool);
    }

    @Bean
    public UpdateUserQuotaUseCase updateUserQuotaUseCase(
            UserStorePort userStore,
            UserQuotaStorePort quotaStore,
            AuditPort auditPort,
            ClockPort clockPort
    ) {
        return new UpdateUserQuotaInteractor(userStore, quotaStore, auditPort, clockPort);
    }
}

