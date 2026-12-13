package io.github.jvpgjava.creatingj.project.adapter.in.web.apidocs.v1;

import io.github.jvpgjava.creatingj.identity.adapter.in.web.security.AuthenticatedUser;
import io.github.jvpgjava.creatingj.project.adapter.in.web.dto.v1.CreateProjectRuleRequest;
import io.github.jvpgjava.creatingj.project.adapter.in.web.dto.v1.ProjectRuleResponse;
import io.github.jvpgjava.creatingj.project.adapter.in.web.dto.v1.UpdateProjectRuleRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "Project Rules", description = "Constituicao de regras de negocio e padroes de codigo por projeto")
public interface ProjectRulesApiDocs {

    @Operation(summary = "Lista regras de negocio e padroes de codigo do projeto")
    @ApiResponse(responseCode = "200", description = "Regras listadas")
    ResponseEntity<ProjectRuleResponse.ProjectRulesListResponse> list(
            String projectId,
            AuthenticatedUser actor
    );

    @Operation(summary = "Cria uma regra de negocio ou padrao de codigo no projeto")
    @ApiResponse(responseCode = "201", description = "Regra criada")
    ResponseEntity<ProjectRuleResponse> create(
            String projectId,
            CreateProjectRuleRequest request,
            AuthenticatedUser actor
    );

    @Operation(summary = "Atualiza uma regra do projeto")
    @ApiResponse(responseCode = "200", description = "Regra atualizada")
    ResponseEntity<ProjectRuleResponse> update(
            String projectId,
            String ruleId,
            UpdateProjectRuleRequest request,
            AuthenticatedUser actor
    );

    @Operation(summary = "Remove uma regra do projeto")
    @ApiResponse(responseCode = "204", description = "Regra removida")
    ResponseEntity<Void> delete(
            String projectId,
            String ruleId,
            AuthenticatedUser actor
    );
}
