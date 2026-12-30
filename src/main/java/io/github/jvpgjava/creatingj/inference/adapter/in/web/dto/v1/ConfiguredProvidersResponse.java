package io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Provedores configurados no pool do harness (somente quem tem chave no env)")
public record ConfiguredProvidersResponse(
        @Schema(description = "Provedores configurados, na ordem do pool")
        List<ConfiguredProviderResponse> providers
) {
}
