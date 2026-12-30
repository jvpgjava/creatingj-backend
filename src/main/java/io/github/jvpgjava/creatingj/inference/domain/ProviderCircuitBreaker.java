package io.github.jvpgjava.creatingj.inference.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Circuit breaker por provedor+modelo: apos N falhas seguidas abre por um
 * periodo de cooldown (o roteador pula o candidato); passado o cooldown,
 * uma unica chamada de prova (half-open) decide fechar ou reabrir.
 * Cancelamento pelo usuario nao conta como falha.
 */
public final class ProviderCircuitBreaker {

    public static final int DEFAULT_FAILURE_THRESHOLD = 3;
    public static final Duration DEFAULT_COOLDOWN = Duration.ofSeconds(60);

    private final int failureThreshold;
    private final Duration cooldown;
    private final Map<String, State> states = new ConcurrentHashMap<>();

    private static final class State {
        private int consecutiveFailures;
        private Instant openUntil;
        private boolean probeInFlight;
    }

    public ProviderCircuitBreaker() {
        this(DEFAULT_FAILURE_THRESHOLD, DEFAULT_COOLDOWN);
    }

    public ProviderCircuitBreaker(int failureThreshold, Duration cooldown) {
        this.failureThreshold = Math.max(1, failureThreshold);
        this.cooldown = cooldown == null || cooldown.isNegative() ? DEFAULT_COOLDOWN : cooldown;
    }

    /** True se o candidato pode ser tentado agora (fechado ou prova half-open livre). */
    public synchronized boolean allowRequest(String key, Instant now) {
        State state = states.get(key);
        if (state == null || state.openUntil == null) {
            return true;
        }
        if (now.isBefore(state.openUntil)) {
            return false;
        }
        return !state.probeInFlight;
    }

    /** Reserva a chamada; em half-open marca a prova como em andamento. */
    public synchronized boolean tryAcquire(String key, Instant now) {
        if (!allowRequest(key, now)) {
            return false;
        }
        State state = states.computeIfAbsent(key, ignored -> new State());
        if (state.openUntil != null && !now.isBefore(state.openUntil)) {
            state.probeInFlight = true;
        }
        return true;
    }

    public synchronized void recordSuccess(String key) {
        State state = states.get(key);
        if (state != null) {
            state.consecutiveFailures = 0;
            state.openUntil = null;
            state.probeInFlight = false;
        }
    }

    public synchronized void recordFailure(String key, Instant now) {
        State state = states.computeIfAbsent(key, ignored -> new State());
        state.probeInFlight = false;
        state.consecutiveFailures++;
        if (state.consecutiveFailures >= failureThreshold) {
            state.openUntil = now.plus(cooldown);
        }
    }

    public synchronized boolean isOpen(String key, Instant now) {
        return !allowRequest(key, now);
    }

    public synchronized int consecutiveFailures(String key) {
        State state = states.get(key);
        return state == null ? 0 : state.consecutiveFailures;
    }
}
