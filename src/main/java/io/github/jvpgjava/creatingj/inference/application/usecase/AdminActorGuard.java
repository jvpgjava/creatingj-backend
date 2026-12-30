package io.github.jvpgjava.creatingj.inference.application.usecase;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.identity.application.port.out.UserStorePort;
import io.github.jvpgjava.creatingj.identity.domain.UserId;

/**
 * Mesma checagem dos demais casos de uso admin: alem da role ADMIN na
 * borda HTTP, o ator precisa existir, estar ativo e ser ADMIN.
 */
final class AdminActorGuard {

    private AdminActorGuard() {
    }

    static void requireAdmin(UserStorePort userStore, UserId actorUserId) {
        userStore.findById(actorUserId)
                .filter(u -> u.isActive() && u.isAdmin())
                .orElseThrow(() -> new DomainException(
                        ErrorCode.FORBIDDEN, "Acesso administrativo negado."));
    }
}
