package io.github.jvpgjava.creatingj.project.adapter.in.web.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Payload para criar regra de negocio ou padrao de codigo do projeto")
public record CreateProjectRuleRequest(
        @Schema(description = "Categoria da regra", example = "BUSINESS_INVARIANT")
        @Size(max = 40) String category,
        @Schema(description = "Titulo curto da regra", example = "Saldo nunca negativo")
        @NotBlank @Size(max = 140) String title,
        @Schema(description = "Descricao detalhada da invariante ou padrao",
                example = "Nenhuma operacao de debito pode deixar o saldo da carteira abaixo de zero.")
        @NotBlank @Size(max = 1600) String content,
        @Schema(description = "Prioridade (menor numero = maior prioridade)", example = "10")
        @Min(1) @Max(1000) Integer priority
) {
}
