package io.github.jvpgjava.creatingj.inference.harness;

import io.github.jvpgjava.creatingj.bootstrap.config.provider.AiProviderProperties;
import io.github.jvpgjava.creatingj.bootstrap.config.provider.ProviderPoolFactory;
import io.github.jvpgjava.creatingj.bootstrap.config.provider.ProviderPoolProperties;
import io.github.jvpgjava.creatingj.bootstrap.config.provider.ProviderPoolProperties.ProviderSettings;
import io.github.jvpgjava.creatingj.inference.domain.PrivacyClass;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderPoolFactoryTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static AiProviderProperties aiProperties() {
        return new AiProviderProperties("https://api.trystac.com/v1", "chave-trystac",
                "z-ai/glm-5.3-flash", "qwen/qwen3.5-9b", "", false, true);
    }

    private static ProviderSettings settings(String apiKey) {
        return new ProviderSettings(apiKey, "", "", "", "", "", "", 0, 0, 0, 0, "");
    }

    @Test
    void onlyTryStacWhenNoOptionalKeysConfigured() {
        var endpoints = ProviderPoolFactory.buildEndpoints(aiProperties(),
                new ProviderPoolProperties(Map.of()), MAPPER,
                Duration.ofSeconds(2), Duration.ofSeconds(5));

        assertThat(endpoints).hasSize(1);
        assertThat(endpoints.get(0).provider()).isEqualTo(ProviderId.TRYSTAC);
        assertThat(endpoints.get(0).models())
                .extracting(m -> m.modelId() + ":" + m.vision())
                .containsExactly("z-ai/glm-5.3-flash:false", "qwen/qwen3.5-9b:true");
    }

    @Test
    void optionalProvidersJoinOnlyWithKeyAndCarryRegistryMetadata() {
        var pool = new ProviderPoolProperties(Map.of(
                "groq", settings("chave-groq"),
                "gemini", settings("chave-gemini"),
                "deepseek", settings(""),
                "cloudflare", settings("token-sem-account")));
        var endpoints = ProviderPoolFactory.buildEndpoints(aiProperties(), pool, MAPPER,
                Duration.ofSeconds(2), Duration.ofSeconds(5));

        // DeepSeek sem chave fica fora; Cloudflare sem account id tambem.
        assertThat(endpoints).extracting(e -> e.provider())
                .containsExactly(ProviderId.TRYSTAC, ProviderId.GEMINI, ProviderId.GROQ);

        var groqModels = endpoints.get(2).models();
        assertThat(groqModels).allSatisfy(model -> {
            assertThat(model.privacy()).isEqualTo(PrivacyClass.NO_TRAINING);
            assertThat(model.contextWindowTokens()).isPositive();
        });
        assertThat(groqModels.stream().anyMatch(m -> m.vision() && m.freeTier())).isTrue();

        var geminiModels = endpoints.get(1).models();
        assertThat(geminiModels.stream().anyMatch(m -> m.freeTier())).isTrue();
        assertThat(geminiModels.stream().anyMatch(m -> m.contextWindowTokens() >= 1_000_000))
                .isTrue();
    }

    @Test
    void cloudflareJoinsWithAccountIdAndKiloNeedsExplicitModel() {
        var pool = new ProviderPoolProperties(Map.of(
                "cloudflare", new ProviderSettings("token", "", "conta-123",
                        "", "", "", "", 0, 0, 0, 0, ""),
                "kilo", settings("chave-kilo"),
                "openrouter", new ProviderSettings("chave-or", "", "",
                        "algum/modelo:free", "none", "none", "none", 0, 0, 0, 0, "")));
        var endpoints = ProviderPoolFactory.buildEndpoints(aiProperties(), pool, MAPPER,
                Duration.ofSeconds(2), Duration.ofSeconds(5));

        assertThat(endpoints).extracting(e -> e.provider())
                .contains(ProviderId.CLOUDFLARE, ProviderId.KILO, ProviderId.OPENROUTER);
        // Kilo sem KILO_MODEL: endpoint sem modelos registrados.
        assertThat(endpoints.stream()
                .filter(e -> e.provider() == ProviderId.KILO)
                .findFirst().orElseThrow().models()).isEmpty();
        // Modelo :free do OpenRouter entra como faixa gratuita (juiz).
        var openRouterModels = endpoints.stream()
                .filter(e -> e.provider() == ProviderId.OPENROUTER)
                .findFirst().orElseThrow().models();
        assertThat(openRouterModels).hasSize(1);
        assertThat(openRouterModels.get(0).freeTier()).isTrue();
    }

    @Test
    void keysNeverAppearInToString() {
        var pool = new ProviderPoolProperties(Map.of("groq", settings("segredo-muito-secreto")));
        assertThat(pool.toString()).doesNotContain("segredo-muito-secreto");
        assertThat(pool.settings("groq").toString()).doesNotContain("segredo-muito-secreto");
        assertThat(aiProperties().toString()).doesNotContain("chave-trystac");
    }

    @Test
    void configuredLimitsAndContextOverrideCatalog() {
        var pool = new ProviderPoolProperties(Map.of(
                "groq", new ProviderSettings("chave", "", "", "", "", "", "",
                        64_000, 1_000, 500_000, 30, "")));
        var endpoints = ProviderPoolFactory.buildEndpoints(aiProperties(), pool, MAPPER,
                Duration.ofSeconds(2), Duration.ofSeconds(5));

        assertThat(endpoints.get(1).models()).allSatisfy(model -> {
            assertThat(model.contextWindowTokens()).isEqualTo(64_000);
            assertThat(model.dailyRequestLimit()).isEqualTo(1_000);
            assertThat(model.dailyTokenLimit()).isEqualTo(500_000);
        });
    }
}
