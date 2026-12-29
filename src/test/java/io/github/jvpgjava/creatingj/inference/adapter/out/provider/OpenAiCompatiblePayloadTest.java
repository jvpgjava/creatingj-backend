package io.github.jvpgjava.creatingj.inference.adapter.out.provider;

import io.github.jvpgjava.creatingj.bootstrap.config.provider.AiProviderProperties;
import io.github.jvpgjava.creatingj.inference.domain.ChatRole;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.ModelProviderException;
import io.github.jvpgjava.creatingj.inference.domain.PromptImage;
import io.github.jvpgjava.creatingj.inference.domain.PromptMessage;
import io.github.jvpgjava.creatingj.inference.domain.ProviderFailureKind;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Payload OpenAI-compatible sem rede: partes de imagem somente onde ha
 * anexo, texto puro no formato antigo e erro do provedor com o status.
 */
class OpenAiCompatiblePayloadTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final OpenAiCompatibleModelGatewayAdapter adapter = new OpenAiCompatibleModelGatewayAdapter(
            new AiProviderProperties("https://api.trystac.com/v1", "dummy", "z-ai/glm-5.3-flash",
                    "qwen/qwen3.5-9b", "", false, true),
            objectMapper, Duration.ofSeconds(2), Duration.ofSeconds(2));

    @Test
    void shouldSerializeImageMessageAsTextAndImageUrlParts() {
        String pngBase64 = Base64.getEncoder().encodeToString(new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
        var request = new GenerationRequest(
                "qwen/qwen3.5-9b",
                List.of(
                        new PromptMessage(ChatRole.SYSTEM, "Seja breve"),
                        new PromptMessage(ChatRole.USER, "O que e isso?",
                                List.of(new PromptImage("image/png", pngBase64)))),
                512, 0.2);

        var payload = objectMapper.readTree(adapter.serializeChatPayload(request, true));
        assertThat(payload.path("model").asString()).isEqualTo("qwen/qwen3.5-9b");
        assertThat(payload.path("stream").asBoolean()).isTrue();
        assertThat(payload.path("messages").get(0).path("content").isString()).isTrue();
        var parts = payload.path("messages").get(1).path("content");
        assertThat(parts.isArray()).isTrue();
        assertThat(parts.size()).isEqualTo(2);
        assertThat(parts.get(0).path("type").asString()).isEqualTo("text");
        assertThat(parts.get(0).path("text").asString()).isEqualTo("O que e isso?");
        assertThat(parts.get(1).path("type").asString()).isEqualTo("image_url");
        assertThat(parts.get(1).path("image_url").path("url").asString())
                .isEqualTo("data:image/png;base64," + pngBase64);
    }

    @Test
    void shouldKeepTextOnlyPayloadExactlyAsBefore() {
        var request = new GenerationRequest(
                "z-ai/glm-5.3-flash",
                List.of(new PromptMessage(ChatRole.USER, "Oi")),
                512, 0.2);

        String json = adapter.serializeChatPayload(request, false);
        var payload = objectMapper.readTree(json);
        assertThat(payload.path("messages").get(0).path("content").isString()).isTrue();
        assertThat(payload.path("messages").get(0).path("content").asString()).isEqualTo("Oi");
        assertThat(json).doesNotContain("image_url");
    }

    @Test
    void shouldReportProviderRejectionWithStatusCode() {
        assertThatCode(() -> OpenAiCompatibleModelGatewayAdapter.verifySuccessStatus(200))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> OpenAiCompatibleModelGatewayAdapter.verifySuccessStatus(400))
                .isInstanceOf(ModelProviderException.class)
                .satisfies(ex -> {
                    var providerError = (ModelProviderException) ex;
                    assertThat(providerError.failureKind()).isEqualTo(ProviderFailureKind.BAD_RESPONSE);
                    assertThat(providerError.getMessage()).contains("HTTP 400");
                });
    }
}
