package io.github.jvpgjava.creatingj.inference.application.port.in;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderTestResult;

public interface TestProviderUseCase {

    /**
     * Testa um provedor pelo slug dele (ex.: {@code groq}, {@code zai}).
     * Slug desconhecido ou provedor sem chave configurada: {@code NOT_FOUND}.
     */
    ProviderTestResult execute(UserId actorUserId, String providerId);
}
