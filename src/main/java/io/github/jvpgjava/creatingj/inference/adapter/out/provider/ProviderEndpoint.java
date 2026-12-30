package io.github.jvpgjava.creatingj.inference.adapter.out.provider;

import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;

import java.util.List;

/**
 * Um provedor configurado do pool: cliente HTTP OpenAI-compatible dele e
 * os modelos registrados. Nao carrega a chave (ela vive so dentro do
 * cliente, vinda do env do servidor).
 */
public record ProviderEndpoint(
        ProviderId provider,
        ModelGatewayPort client,
        List<ProviderModelDescriptor> models
) {

    public ProviderEndpoint {
        models = models == null ? List.of() : List.copyOf(models);
    }
}
