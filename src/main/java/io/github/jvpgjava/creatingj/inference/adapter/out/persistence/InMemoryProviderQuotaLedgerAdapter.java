package io.github.jvpgjava.creatingj.inference.adapter.out.persistence;

import io.github.jvpgjava.creatingj.inference.application.port.out.ProviderQuotaLedgerPort;
import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;
import io.github.jvpgjava.creatingj.inference.domain.ProviderQuotaUsage;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Ledger em memoria usado quando a persistencia JDBC esta desligada
 * (perfil de teste). Em producao vale o adapter JDBC duravel.
 */
@Component
@ConditionalOnProperty(name = "creatingj.persistence.jdbc.enabled", havingValue = "false")
public final class InMemoryProviderQuotaLedgerAdapter implements ProviderQuotaLedgerPort {

    private record Key(String descriptorKey, LocalDate dayUtc) {
    }

    private static final class Counters {
        private long requests;
        private long promptTokens;
        private long completionTokens;
        private long failures;
    }

    private final Map<Key, Counters> store = new ConcurrentHashMap<>();
    private final Map<Key, ProviderModelDescriptor> descriptors = new ConcurrentHashMap<>();

    @Override
    public Map<String, ProviderQuotaUsage> usageForDay(LocalDate dayUtc) {
        return store.entrySet().stream()
                .filter(entry -> entry.getKey().dayUtc().equals(dayUtc))
                .collect(Collectors.toMap(
                        entry -> entry.getKey().descriptorKey(),
                        entry -> toUsage(entry.getKey(), entry.getValue())));
    }

    @Override
    public synchronized void recordAttempt(
            ProviderModelDescriptor descriptor, LocalDate dayUtc, Instant now) {
        counters(descriptor, dayUtc).requests++;
    }

    @Override
    public synchronized void recordOutcome(
            ProviderModelDescriptor descriptor,
            LocalDate dayUtc,
            TokenUsage usage,
            boolean success,
            Instant now
    ) {
        Counters counters = counters(descriptor, dayUtc);
        if (success) {
            TokenUsage resolved = usage == null ? TokenUsage.empty() : usage;
            counters.promptTokens += resolved.promptTokens();
            counters.completionTokens += resolved.completionTokens();
        } else {
            counters.failures++;
        }
    }

    private Counters counters(ProviderModelDescriptor descriptor, LocalDate dayUtc) {
        Key key = new Key(descriptor.key(), dayUtc);
        descriptors.putIfAbsent(key, descriptor);
        return store.computeIfAbsent(key, ignored -> new Counters());
    }

    private ProviderQuotaUsage toUsage(Key key, Counters counters) {
        ProviderModelDescriptor descriptor = descriptors.get(key);
        return new ProviderQuotaUsage(
                descriptor.provider(), descriptor.modelId(), key.dayUtc(),
                counters.requests, counters.promptTokens, counters.completionTokens, counters.failures);
    }
}
