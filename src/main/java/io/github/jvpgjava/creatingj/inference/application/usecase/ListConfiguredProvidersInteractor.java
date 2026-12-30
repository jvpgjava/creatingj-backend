package io.github.jvpgjava.creatingj.inference.application.usecase;

import io.github.jvpgjava.creatingj.identity.application.port.out.UserStorePort;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.inference.application.port.in.ListConfiguredProvidersUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.out.ProviderPoolPort;
import io.github.jvpgjava.creatingj.inference.domain.ConfiguredProvider;

import java.util.List;

public final class ListConfiguredProvidersInteractor implements ListConfiguredProvidersUseCase {

    private final UserStorePort userStore;
    private final ProviderPoolPort providerPool;

    public ListConfiguredProvidersInteractor(UserStorePort userStore, ProviderPoolPort providerPool) {
        this.userStore = userStore;
        this.providerPool = providerPool;
    }

    @Override
    public List<ConfiguredProvider> execute(UserId actorUserId) {
        AdminActorGuard.requireAdmin(userStore, actorUserId);
        return providerPool.configuredProviders();
    }
}
