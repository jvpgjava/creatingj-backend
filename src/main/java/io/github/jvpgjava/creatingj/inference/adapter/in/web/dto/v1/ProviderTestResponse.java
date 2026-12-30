package io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado do teste isolado de um provedor (sem chave e sem corpo do provedor)")
public record ProviderTestResponse(
        @Schema(description = "Slug do provedor testado", example = "zai")
        String provider,
        @Schema(description = "Modelo de chat padrao testado", example = "glm-4.7-flash")
        String model,
        @Schema(description = "Status do teste: OK ou ERROR", example = "OK")
        String status,
        @Schema(description = "Latencia da chamada em milissegundos", example = "842")
        long latencyMs,
        @Schema(description = "Tipo do erro quando status=ERROR (UNAUTHORIZED, RATE_LIMITED, "
                + "TIMEOUT, UNAVAILABLE, BAD_RESPONSE ou CANCELLED); nulo quando OK",
                example = "UNAUTHORIZED", nullable = true)
        String errorKind
) {
}
