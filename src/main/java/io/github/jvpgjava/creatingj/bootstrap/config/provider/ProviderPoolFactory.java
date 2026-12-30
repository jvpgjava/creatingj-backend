package io.github.jvpgjava.creatingj.bootstrap.config.provider;

import io.github.jvpgjava.creatingj.bootstrap.config.provider.ProviderPoolProperties.ProviderSettings;
import io.github.jvpgjava.creatingj.inference.adapter.out.provider.OpenAiCompatibleModelGatewayAdapter;
import io.github.jvpgjava.creatingj.inference.adapter.out.provider.ProviderEndpoint;
import io.github.jvpgjava.creatingj.inference.domain.PrivacyClass;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Monta o pool do harness a partir do env do servidor. TryStac (GLM de
 * chat + Qwen de visao) e o provedor base e funciona sozinho; DeepSeek,
 * Gemini, Groq, Z.ai, Kilo, OpenRouter e Cloudflare so entram quando a
 * chave deles existe no env. Modelos/contexto/limites padrao do catalogo
 * sao sobrescreviveis por env (ver README); "none" desliga um slot.
 * Nenhuma chave e logada ou devolvida.
 */
public final class ProviderPoolFactory {

    private ProviderPoolFactory() {
    }

    private record Slot(String defaultModel, int quality, int speed, boolean vision, boolean freeTier) {
    }

    private record Catalog(
            String defaultBaseUrl,
            PrivacyClass privacy,
            int contextTokens,
            int requestsPerMinute,
            Slot chat,
            Slot fast,
            Slot quality,
            Slot vision
    ) {
    }

    private static final Map<ProviderId, Catalog> CATALOG = Map.of(
            ProviderId.DEEPSEEK, new Catalog(
                    "https://api.deepseek.com/v1", PrivacyClass.MAY_TRAIN, 128_000, 0,
                    new Slot("deepseek-flash", 80, 70, false, false),
                    new Slot("deepseek-flash", 80, 78, false, false),
                    new Slot("deepseek-v4-pro", 88, 45, false, false),
                    new Slot("", 0, 0, true, false)),
            ProviderId.GEMINI, new Catalog(
                    "https://generativelanguage.googleapis.com/v1beta/openai",
                    PrivacyClass.MAY_TRAIN, 1_000_000, 0,
                    new Slot("gemini-3.5-flash-lite", 82, 90, true, true),
                    new Slot("gemini-3.5-flash-lite", 82, 92, true, true),
                    new Slot("gemini-3.8-flash", 92, 55, true, true),
                    new Slot("gemini-3.5-flash-lite", 82, 90, true, true)),
            ProviderId.GROQ, new Catalog(
                    "https://api.groq.com/openai/v1", PrivacyClass.NO_TRAINING, 128_000, 30,
                    new Slot("openai/gpt-oss-120b", 80, 95, false, true),
                    new Slot("openai/gpt-oss-20b", 62, 99, false, true),
                    new Slot("openai/gpt-oss-120b", 82, 93, false, true),
                    new Slot("qwen/qwen3.8-27b", 74, 88, true, true)),
            // Z.ai: faixa free real (flash) e doc oficial diz que nao treina
            // com conteudo enviado pela API -> NO_TRAINING.
            ProviderId.ZAI, new Catalog(
                    "https://api.z.ai/api/paas/v4", PrivacyClass.NO_TRAINING, 128_000, 0,
                    new Slot("glm-4.7-flash", 80, 88, false, true),
                    new Slot("glm-4.5-flash", 60, 92, false, true),
                    new Slot("glm-4.7-flash", 84, 80, false, true),
                    new Slot("glm-4.6v-flash", 74, 85, true, true)),
            ProviderId.KILO, new Catalog(
                    "https://api.kilo.ai/api/gateway", PrivacyClass.UNKNOWN, 128_000, 0,
                    // Sem modelo padrao confiavel: defina KILO_MODEL no env.
                    new Slot("", 75, 65, false, false),
                    new Slot("", 60, 85, false, false),
                    new Slot("", 88, 55, false, false),
                    new Slot("", 70, 65, true, false)),
            ProviderId.OPENROUTER, new Catalog(
                    "https://openrouter.ai/api/v1", PrivacyClass.UNKNOWN, 128_000, 0,
                    new Slot("openrouter/free", 78, 60, false, true),
                    new Slot("openrouter/free", 70, 75, false, true),
                    new Slot("openrouter/free", 80, 58, false, true),
                    new Slot("openrouter/free", 72, 60, true, true)),
            ProviderId.CLOUDFLARE, new Catalog(
                    "https://api.cloudflare.com/client/v4/accounts/{accountId}/ai/v1",
                    PrivacyClass.NO_TRAINING, 32_768, 0,
                    new Slot("@cf/meta/llama-3.3-70b-instruct-fp8-fast", 76, 85, false, true),
                    new Slot("@cf/meta/llama-3.1-8b-instruct-fast", 55, 95, false, true),
                    new Slot("@cf/meta/llama-3.3-70b-instruct-fp8-fast", 78, 83, false, true),
                    new Slot("@cf/meta/llama-3.2-11b-vision-instruct", 65, 80, true, true))
    );

    public static List<ProviderEndpoint> buildEndpoints(
            AiProviderProperties aiProperties,
            ProviderPoolProperties poolProperties,
            ObjectMapper objectMapper,
            Duration connectTimeout,
            Duration requestTimeout
    ) {
        List<ProviderEndpoint> endpoints = new ArrayList<>();
        endpoints.add(trystacEndpoint(aiProperties, poolProperties, objectMapper,
                connectTimeout, requestTimeout));
        for (ProviderId provider : List.of(
                ProviderId.DEEPSEEK, ProviderId.GEMINI, ProviderId.GROQ, ProviderId.ZAI,
                ProviderId.KILO, ProviderId.OPENROUTER, ProviderId.CLOUDFLARE)) {
            ProviderSettings settings = poolProperties.settings(provider.slug());
            if (!settings.hasApiKey()) {
                continue;
            }
            if (provider == ProviderId.CLOUDFLARE && settings.accountId().isBlank()
                    && !settings.baseUrl().contains("/accounts/")) {
                // Sem account id nao ha endpoint; nao quebra a subida por
                // configuracao parcial de provedor opcional.
                continue;
            }
            endpoints.add(optionalEndpoint(provider, settings, aiProperties.strictUrlValidation(),
                    objectMapper, connectTimeout, requestTimeout));
        }
        return List.copyOf(endpoints);
    }

    private static ProviderEndpoint trystacEndpoint(
            AiProviderProperties aiProperties,
            ProviderPoolProperties poolProperties,
            ObjectMapper objectMapper,
            Duration connectTimeout,
            Duration requestTimeout
    ) {
        ProviderSettings limits = poolProperties.settings(ProviderId.TRYSTAC.slug());
        int context = limits.contextTokens() > 0 ? limits.contextTokens() : 128_000;
        List<ProviderModelDescriptor> models = dedupe(List.of(
                ProviderModelDescriptor.builder(ProviderId.TRYSTAC, aiProperties.chatModel())
                        .qualityScore(78).speedScore(88)
                        .contextWindowTokens(context)
                        .privacy(PrivacyClass.UNKNOWN)
                        .dailyRequestLimit(limits.dailyRequestLimit())
                        .dailyTokenLimit(limits.dailyTokenLimit())
                        .requestsPerMinute(limits.requestsPerMinute())
                        .build(),
                ProviderModelDescriptor.builder(ProviderId.TRYSTAC, aiProperties.visionModel())
                        .vision(true)
                        .qualityScore(62).speedScore(80)
                        .contextWindowTokens(context)
                        .privacy(PrivacyClass.UNKNOWN)
                        .dailyRequestLimit(limits.dailyRequestLimit())
                        .dailyTokenLimit(limits.dailyTokenLimit())
                        .requestsPerMinute(limits.requestsPerMinute())
                        .build()));
        var client = new OpenAiCompatibleModelGatewayAdapter(
                aiProperties, objectMapper, connectTimeout, requestTimeout);
        return new ProviderEndpoint(ProviderId.TRYSTAC, client, models);
    }

    private static ProviderEndpoint optionalEndpoint(
            ProviderId provider,
            ProviderSettings settings,
            boolean strictUrlValidation,
            ObjectMapper objectMapper,
            Duration connectTimeout,
            Duration requestTimeout
    ) {
        Catalog catalog = CATALOG.get(provider);
        String baseUrl = settings.baseUrl().isBlank() ? catalog.defaultBaseUrl() : settings.baseUrl();
        baseUrl = baseUrl.replace("{accountId}", settings.accountId());
        AiProviderProperties.validateProviderUrl(baseUrl, strictUrlValidation);

        int context = settings.contextTokens() > 0 ? settings.contextTokens() : catalog.contextTokens();
        int rpm = settings.requestsPerMinute() > 0
                ? settings.requestsPerMinute() : catalog.requestsPerMinute();
        List<ProviderModelDescriptor> models = new ArrayList<>();
        addSlot(models, provider, catalog, settings.chatModel(), catalog.chat(), context, rpm, settings);
        addSlot(models, provider, catalog, settings.fastModel(), catalog.fast(), context, rpm, settings);
        addSlot(models, provider, catalog, settings.qualityModel(), catalog.quality(), context, rpm,
                settings);
        addSlot(models, provider, catalog, settings.visionModel(), catalog.vision(), context, rpm, settings);

        Map<String, String> headers = new LinkedHashMap<>();
        if (provider == ProviderId.OPENROUTER && !settings.httpReferer().isBlank()) {
            headers.put("HTTP-Referer", settings.httpReferer());
            headers.put("X-Title", "CreatingJ");
        }
        var client = new OpenAiCompatibleModelGatewayAdapter(
                provider.slug(), baseUrl, settings.apiKey(), headers,
                objectMapper, connectTimeout, requestTimeout);
        return new ProviderEndpoint(provider, client, dedupe(models));
    }

    private static void addSlot(
            List<ProviderModelDescriptor> models,
            ProviderId provider,
            Catalog catalog,
            String configuredModel,
            Slot slot,
            int context,
            int rpm,
            ProviderSettings settings
    ) {
        String modelId = configuredModel.isBlank() ? slot.defaultModel() : configuredModel;
        if (modelId == null || modelId.isBlank() || "none".equalsIgnoreCase(modelId)
                || "-".equals(modelId)) {
            return;
        }
        boolean freeTier = slot.freeTier()
                || modelId.endsWith(":free")
                || modelId.contains("/free");
        models.add(ProviderModelDescriptor.builder(provider, modelId)
                .vision(slot.vision())
                .qualityScore(slot.quality())
                .speedScore(slot.speed())
                .freeTier(freeTier)
                .privacy(catalog.privacy())
                .contextWindowTokens(context)
                .dailyRequestLimit(settings.dailyRequestLimit())
                .dailyTokenLimit(settings.dailyTokenLimit())
                .requestsPerMinute(rpm)
                .build());
    }

    /** Mesmo modelo em varios slots vira um descritor so (melhor de cada). */
    static List<ProviderModelDescriptor> dedupe(List<ProviderModelDescriptor> models) {
        Map<String, ProviderModelDescriptor> byKey = new LinkedHashMap<>();
        for (ProviderModelDescriptor model : models) {
            byKey.merge(model.key(), model, (current, next) ->
                    ProviderModelDescriptor.builder(current.provider(), current.modelId())
                            .vision(current.vision() || next.vision())
                            .streaming(current.streaming() && next.streaming())
                            .contextWindowTokens(Math.max(
                                    current.contextWindowTokens(), next.contextWindowTokens()))
                            .maxOutputTokens(Math.max(current.maxOutputTokens(), next.maxOutputTokens()))
                            .qualityScore(Math.max(current.qualityScore(), next.qualityScore()))
                            .speedScore(Math.max(current.speedScore(), next.speedScore()))
                            .freeTier(current.freeTier() || next.freeTier())
                            .privacy(current.privacy())
                            .dailyRequestLimit(current.dailyRequestLimit())
                            .dailyTokenLimit(current.dailyTokenLimit())
                            .requestsPerMinute(current.requestsPerMinute())
                            .build());
        }
        return List.copyOf(byKey.values());
    }
}
