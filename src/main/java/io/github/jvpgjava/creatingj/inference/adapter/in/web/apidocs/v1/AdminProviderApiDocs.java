package io.github.jvpgjava.creatingj.inference.adapter.in.web.apidocs.v1;

import io.github.jvpgjava.creatingj.identity.adapter.in.web.security.AuthenticatedUser;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1.ConfiguredProvidersResponse;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1.ProviderTestResponse;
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

@Tag(name = "Admin Providers",
        description = "Pool de provedores de IA configurado no servidor (restrito a ADMIN)")
@SecurityRequirement(name = "bearerAuth")
@SecurityRequirement(name = "cookieAuth")
public interface AdminProviderApiDocs {

    @Operation(
            operationId = "listConfiguredProviders",
            summary = "Listar provedores configurados no pool",
            description = "Lista somente os provedores com chave configurada no env do servidor, "
                    + "com modelos e privacidade registrada. Nenhuma chave, URL ou account id e devolvido."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Provedores configurados",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ConfiguredProvidersResponse.class))),
            @ApiResponse(responseCode = "401", description = "Nao autenticado",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Sem privilegio administrativo",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<ConfiguredProvidersResponse> listProviders(AuthenticatedUser actor);

    @Operation(
            operationId = "testProvider",
            summary = "Testar um provedor isolado",
            description = "Faz uma chamada minima somente no provedor pedido, no modelo de chat "
                    + "padrao dele e sem fallback. Retorna status, latencia e tipo do erro; "
                    + "nunca a chave nem o corpo da resposta do provedor. Consome uma "
                    + "requisicao da cota do provedor."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resultado do teste (OK ou ERROR tipado)",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ProviderTestResponse.class))),
            @ApiResponse(responseCode = "401", description = "Nao autenticado",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Sem privilegio administrativo",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404",
                    description = "Provedor desconhecido, sem chave configurada ou sem modelo de chat",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<ProviderTestResponse> testProvider(
            @Parameter(description = "Slug do provedor (trystac, deepseek, gemini, groq, zai, "
                    + "kilo, openrouter ou cloudflare)", example = "zai")
            String providerId,
            AuthenticatedUser actor
    );
}
