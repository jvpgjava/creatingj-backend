package io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Modelo registrado de um provedor configurado (sem nenhum segredo)")
public record ProviderModelResponse(
        @Schema(description = "Identificador do modelo no provedor", example = "glm-4.7-flash")
        String modelId,
        @Schema(description = "Se o modelo aceita imagem (visao)", example = "false")
        boolean vision,
        @Schema(description = "Se o modelo tem faixa gratuita utilizavel", example = "true")
        boolean freeTier,
        @Schema(description = "Postura de privacidade registrada: NO_TRAINING, MAY_TRAIN ou UNKNOWN",
                example = "NO_TRAINING")
        String privacy
) {
}
