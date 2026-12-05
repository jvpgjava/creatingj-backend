package io.github.jvpgjava.creatingj.memory.adapter.in.web.apidocs.v1;

import io.github.jvpgjava.creatingj.identity.adapter.in.web.security.AuthenticatedUser;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.CreateUserMemoryRequest;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.ExportUserMemoriesResponse;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.ImportUserMemoriesRequest;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.ImportUserMemoriesResponse;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.UpdateUserMemoryRequest;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.UserMemoriesResponse;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.dto.v1.UserMemoryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

@Tag(name = "Memories", description = "Memorias portaveis do usuario injetadas automaticamente no contexto da IA")
@SecurityRequirement(name = "bearerAuth")
@SecurityRequirement(name = "cookieAuth")
public interface MemoryApiDocs {

    @Operation(
            operationId = "listUserMemories",
            summary = "Listar memorias portaveis da conta",
            description = "Retorna todas as memorias isoladas do usuario autenticado."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de memorias",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = UserMemoriesResponse.class))),
            @ApiResponse(responseCode = "401", description = "Nao autenticado",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<UserMemoriesResponse> list(AuthenticatedUser actor);

    @Operation(
            operationId = "createUserMemory",
            summary = "Criar memoria portavel manual",
            description = "Adiciona uma nova memoria de contexto/preferencia na conta do usuario."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Memoria criada",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = UserMemoryResponse.class))),
            @ApiResponse(responseCode = "400", description = "Entrada invalida ou bloqueada por seguranca",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Memoria duplicada ou limite atingido",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<UserMemoryResponse> create(CreateUserMemoryRequest request, AuthenticatedUser actor);

    @Operation(
            operationId = "updateUserMemory",
            summary = "Atualizar ou ativar/desativar memoria",
            description = "Edita categoria, titulo, conteudo ou alterna se a memoria entra no contexto da IA."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Memoria atualizada",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = UserMemoryResponse.class))),
            @ApiResponse(responseCode = "404", description = "Memoria nao encontrada",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<UserMemoryResponse> update(
            @Parameter(description = "UUID da memoria") String memoryId,
            UpdateUserMemoryRequest request,
            AuthenticatedUser actor
    );

    @Operation(
            operationId = "deleteUserMemory",
            summary = "Excluir memoria da conta",
            description = "Remove permanentemente a memoria pertencente ao usuario autenticado."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Memoria excluida"),
            @ApiResponse(responseCode = "404", description = "Memoria nao encontrada",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<Void> delete(
            @Parameter(description = "UUID da memoria") String memoryId,
            AuthenticatedUser actor
    );

    @Operation(
            operationId = "importUserMemories",
            summary = "Importar memorias em lote (ChatGPT, Claude, Gemini, Markdown ou JSON)",
            description = "Importa memorias portaveis com deduplicacao, "
                    + "redaction de segredos e filtro anti-prompt-injection."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resultado da importacao",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ImportUserMemoriesResponse.class))),
            @ApiResponse(responseCode = "400", description = "Nenhuma memoria valida encontrada",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<ImportUserMemoriesResponse> importMemories(
            ImportUserMemoriesRequest request,
            AuthenticatedUser actor
    );

    @Operation(
            operationId = "exportUserMemories",
            summary = "Exportar memorias portaveis em JSON e Markdown",
            description = "Exporta todas as memorias do usuario em formato aberto para portabilidade."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pacote de memorias exportado",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ExportUserMemoriesResponse.class)))
    })
    ResponseEntity<ExportUserMemoriesResponse> export(
            @Parameter(description = "Formato solicitado: json ou markdown", example = "json") String format,
            AuthenticatedUser actor
    );
}
