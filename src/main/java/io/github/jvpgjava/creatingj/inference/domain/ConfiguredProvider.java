package io.github.jvpgjava.creatingj.inference.domain;

import java.util.List;

/**
 * Um provedor presente no pool (chave configurada no env do servidor) e os
 * modelos registrados dele. Nunca carrega chave, URL nem account id: e a
 * visao segura para a tela admin.
 */
public record ConfiguredProvider(
        ProviderId provider,
        List<ProviderModelDescriptor> models
) {

    public ConfiguredProvider {
        models = models == null ? List.of() : List.copyOf(models);
    }

    /** Privacidade registrada do provedor (a dos modelos dele). */
    public PrivacyClass privacy() {
        return models.isEmpty() ? PrivacyClass.UNKNOWN : models.get(0).privacy();
    }
}
