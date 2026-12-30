package io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Provedor com chave configurada no env do servidor (a chave nunca e devolvida)")
public record ConfiguredProviderResponse(
        @Schema(description = "Slug do provedor", example = "zai")
        String provider,
        @Schema(description = "Postura de privacidade registrada: NO_TRAINING, MAY_TRAIN ou UNKNOWN",
                example = "NO_TRAINING")
        String privacy,
        @Schema(description = "Modelos registrados do provedor, na ordem do catalogo")
        List<ProviderModelResponse> models
) {
}
