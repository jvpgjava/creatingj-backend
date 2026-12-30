package io.github.jvpgjava.creatingj.inference.application.usecase;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.identity.application.port.out.UserStorePort;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.inference.application.port.in.TestProviderUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.out.ProviderPoolPort;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderTestResult;

public final class TestProviderInteractor implements TestProviderUseCase {

    private final UserStorePort userStore;
    private final ProviderPoolPort providerPool;

    public TestProviderInteractor(UserStorePort userStore, ProviderPoolPort providerPool) {
        this.userStore = userStore;
        this.providerPool = providerPool;
    }

    @Override
    public ProviderTestResult execute(UserId actorUserId, String providerId) {
        AdminActorGuard.requireAdmin(userStore, actorUserId);
        ProviderId provider = ProviderId.fromSlug(providerId)
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND,
                        "Provedor nao configurado no servidor."));
        return providerPool.testProvider(provider);
    }
}
