package io.github.jvpgjava.creatingj.project.adapter.in.web.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@Schema(description = "Payload para atualizar regra de negocio ou padrao de codigo do projeto")
public record UpdateProjectRuleRequest(
        @Size(max = 40) String category,
        @Size(max = 140) String title,
        @Size(max = 1600) String content,
        @Min(1) @Max(1000) Integer priority,
        Boolean enabled
) {
}
