package io.github.jvpgjava.creatingj.inference.application.port.in;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.inference.domain.ConfiguredProvider;

import java.util.List;

public interface ListConfiguredProvidersUseCase {

    List<ConfiguredProvider> execute(UserId actorUserId);
}
