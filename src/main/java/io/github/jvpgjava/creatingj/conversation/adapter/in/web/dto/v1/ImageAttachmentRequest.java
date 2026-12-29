package io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Imagem anexada a mensagem (maximo de 4 por mensagem, 5 MiB cada). "
        + "O servidor confere o tipo pelos bytes reais e nao persiste o base64.")
public record ImageAttachmentRequest(
        @Schema(description = "Nome do arquivo da imagem, usado na nota do historico",
                example = "print-erro.png")
        String name,
        @Schema(description = "Tipo da imagem: image/png, image/jpeg, image/webp ou image/gif",
                example = "image/png")
        String mime,
        @Schema(description = "Conteudo da imagem em base64, sem o prefixo data URI")
        String dataBase64
) {
}
