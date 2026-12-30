package io.github.jvpgjava.creatingj.inference.application.port.out;

import io.github.jvpgjava.creatingj.inference.domain.ConfiguredProvider;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderTestResult;

import java.util.List;

/**
 * Visao administrativa do pool de provedores do harness: quem esta
 * configurado (sem segredo) e o teste isolado de um provedor.
 */
public interface ProviderPoolPort {

    /** Provedores com chave configurada no env, na ordem do pool. */
    List<ConfiguredProvider> configuredProviders();

    /**
     * Chama somente o provedor pedido, no modelo de chat padrao dele, sem
     * fallback para outro provedor.
     *
     * @throws io.github.jvpgjava.creatingj.common.domain.DomainException
     *         com {@code NOT_FOUND} se o provedor nao estiver no pool
     *         (sem chave) ou nao tiver modelo de chat registrado
     */
    ProviderTestResult testProvider(ProviderId provider);
}
