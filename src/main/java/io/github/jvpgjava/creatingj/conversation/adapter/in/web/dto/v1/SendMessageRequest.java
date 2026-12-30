package io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Payload para envio de uma mensagem de usuario na conversa")
public record SendMessageRequest(
        @Schema(description = "Texto da mensagem a ser enviada ao modelo",
                example = "Quais camadas fazem parte do monólito modular hexagonal do CreatingJ?")
        @NotBlank @Size(max = 16000) String content,
        @Schema(description = "ID opcional de projeto para ativar RAG automatico e regras de negocio do projeto")
        @Size(max = 64) String projectId,
        @Schema(description = "Modo opcional da IA: DEFAULT, EDU (ensino/onboarding) ou ARCHITECT (design patterns)",
                example = "DEFAULT")
        @Size(max = 32) String assistantMode,
        @Schema(description = "Imagens opcionais da mensagem (maximo de 4, 5 MiB cada, "
                + "png/jpeg/webp/gif). Com imagem, a resposta vem do modelo de visao configurado.")
        List<ImageAttachmentRequest> attachments,
        @Schema(description = "Preferencia de roteamento do harness: AUTO, FAST (Rapido), "
                + "QUALITY (Qualidade) ou PRIVATE (Privado, so provedores que nao treinam "
                + "com os dados). Omitido = AUTO.",
                example = "AUTO")
        @Size(max = 32) String routingPreference
) {

    public SendMessageRequest(String content) {
        this(content, null, null, null, null);
    }

    public SendMessageRequest(String content, String projectId) {
        this(content, projectId, null, null, null);
    }

    public SendMessageRequest(String content, String projectId, String assistantMode) {
        this(content, projectId, assistantMode, null, null);
    }

    public SendMessageRequest(
            String content, String projectId, String assistantMode,
            List<ImageAttachmentRequest> attachments) {
        this(content, projectId, assistantMode, attachments, null);
    }
}
