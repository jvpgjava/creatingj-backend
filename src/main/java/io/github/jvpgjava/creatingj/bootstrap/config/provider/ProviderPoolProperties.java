package io.github.jvpgjava.creatingj.bootstrap.config.provider;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Map;

/**
 * Pool opcional de provedores do harness. Tudo vem de variavel de
 * ambiente do servidor (em producao: /etc/creatingj/backend.env); nao ha
 * tela admin para chaves e nenhuma chave e logada (toString redigido).
 * Provedor sem chave simplesmente nao entra no pool.
 */
@ConfigurationProperties(prefix = "creatingj.provider.pool")
public final class ProviderPoolProperties {

    private final Map<String, ProviderSettings> providers;

    public ProviderPoolProperties(@DefaultValue Map<String, ProviderSettings> providers) {
        this.providers = providers == null ? Map.of() : Map.copyOf(providers);
    }

    public Map<String, ProviderSettings> providers() {
        return providers;
    }

    public ProviderSettings settings(String slug) {
        ProviderSettings settings = providers.get(slug);
        return settings == null ? ProviderSettings.empty() : settings;
    }

    @Override
    public String toString() {
        return "ProviderPoolProperties{providers=" + providers.keySet() + ", apiKeys=<redacted>}";
    }

    /**
     * Configuracao de um provedor. Campos vazios usam o padrao do catalogo
     * da factory; modelo "none" desliga aquele slot; limites 0 = sem teto
     * conhecido configurado.
     */
    public record ProviderSettings(
            @DefaultValue("") String apiKey,
            @DefaultValue("") String baseUrl,
            @DefaultValue("") String accountId,
            @DefaultValue("") String chatModel,
            @DefaultValue("") String fastModel,
            @DefaultValue("") String qualityModel,
            @DefaultValue("") String visionModel,
            @DefaultValue("0") int contextTokens,
            @DefaultValue("0") long dailyRequestLimit,
            @DefaultValue("0") long dailyTokenLimit,
            @DefaultValue("0") int requestsPerMinute,
            @DefaultValue("") String httpReferer
    ) {

        public ProviderSettings {
            apiKey = apiKey == null ? "" : apiKey.trim();
            baseUrl = baseUrl == null ? "" : baseUrl.trim();
            accountId = accountId == null ? "" : accountId.trim();
            chatModel = chatModel == null ? "" : chatModel.trim();
            fastModel = fastModel == null ? "" : fastModel.trim();
            qualityModel = qualityModel == null ? "" : qualityModel.trim();
            visionModel = visionModel == null ? "" : visionModel.trim();
            httpReferer = httpReferer == null ? "" : httpReferer.trim();
        }

        public static ProviderSettings empty() {
            return new ProviderSettings("", "", "", "", "", "", "", 0, 0, 0, 0, "");
        }

        /**
         * Chave de verdade no env. Placeholder de template
         * ({@code __COLE_AQUI__} e afins) conta como SEM chave: o provedor
         * nao entra no pool em vez de falhar autenticacao a cada chamada.
         */
        public boolean hasApiKey() {
            return isRealApiKey(apiKey);
        }

        static boolean isRealApiKey(String raw) {
            if (raw == null || raw.isBlank()) {
                return false;
            }
            String value = raw.trim();
            String upper = value.toUpperCase(java.util.Locale.ROOT);
            if (upper.contains("COLE_AQUI") || upper.contains("COLE-AQUI")
                    || upper.contains("PLACEHOLDER")
                    || upper.contains("CHANGEME") || upper.contains("CHANGE_ME")
                    || upper.contains("CHANGE-ME")
                    || upper.contains("YOUR_API_KEY") || upper.contains("YOUR-API-KEY")
                    || upper.contains("SUA_CHAVE") || upper.contains("SUA-CHAVE")) {
                return false;
            }
            if (value.startsWith("__") && value.endsWith("__") && value.length() > 4) {
                return false;
            }
            if (value.startsWith("<") && value.endsWith(">")) {
                return false;
            }
            if (value.startsWith("${") && value.endsWith("}")) {
                return false;
            }
            return !upper.equals("TODO") && !upper.equals("XXX")
                    && !upper.equals("NONE") && !upper.equals("NULL");
        }

        @Override
        public String toString() {
            return "ProviderSettings{apiKey=<redacted>, baseUrl='" + baseUrl + '\''
                    + ", chatModel='" + chatModel + '\'' + '}';
        }
    }
}
