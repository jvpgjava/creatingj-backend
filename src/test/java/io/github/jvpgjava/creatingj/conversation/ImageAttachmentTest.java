package io.github.jvpgjava.creatingj.conversation;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.ImageAttachmentRequest;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.dto.v1.SendMessageRequest;
import io.github.jvpgjava.creatingj.conversation.adapter.in.web.mapper.v1.ConversationHttpMapper;
import io.github.jvpgjava.creatingj.conversation.domain.ImageAttachment;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageAttachmentTest {

    private static final byte[] PNG_HEADER = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
    private static final byte[] JPEG_HEADER = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0};
    private static final byte[] GIF_HEADER = "GIF89a".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    private static final byte[] WEBP_HEADER = {
            'R', 'I', 'F', 'F', 0x10, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};

    private static String base64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    @Test
    void shouldAcceptPngJpegWebpAndGifByMagicBytes() {
        assertThat(ImageAttachment.of("print.png", "image/png", base64(PNG_HEADER)).note())
                .isEqualTo("[imagem: print.png]");
        assertThat(ImageAttachment.of("foto.jpg", "image/jpeg", base64(JPEG_HEADER)).mime())
                .isEqualTo("image/jpeg");
        assertThat(ImageAttachment.of("anim.gif", "image/gif", base64(GIF_HEADER)).mime())
                .isEqualTo("image/gif");
        assertThat(ImageAttachment.of("foto.webp", "IMAGE/WEBP", base64(WEBP_HEADER)).mime())
                .isEqualTo("image/webp");
    }

    @Test
    void shouldRejectInvalidBase64WithHonestValidationError() {
        assertThatThrownBy(() -> ImageAttachment.of("print.png", "image/png", "!!!nao-e-base64!!!"))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
        assertThatThrownBy(() -> ImageAttachment.of("print.png", "image/png", "!!!nao-e-base64!!!"))
                .hasMessageContaining("base64 invalido")
                .hasMessageContaining("print.png");
    }

    @Test
    void shouldRejectUnsupportedMimeAndMagicByteMismatch() {
        assertThatThrownBy(() -> ImageAttachment.of("print.bmp", "image/bmp", base64(PNG_HEADER)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("nao suportado");
        // Bytes de PNG declarados como JPEG: a palavra do cliente nao basta.
        assertThatThrownBy(() -> ImageAttachment.of("print.jpg", "image/jpeg", base64(PNG_HEADER)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("nao confere com o tipo declarado");
        assertThatThrownBy(() -> ImageAttachment.of("texto.png", "image/png",
                base64("isto nao e uma imagem".getBytes(java.nio.charset.StandardCharsets.UTF_8))))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("nao confere");
        assertThatThrownBy(() -> ImageAttachment.of("vazia.png", "image/png", "  "))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("sem dados");
    }

    @Test
    void shouldRejectImageLargerThanFiveMebibytesDecoded() {
        byte[] huge = new byte[ImageAttachment.MAX_IMAGE_BYTES + 1];
        System.arraycopy(PNG_HEADER, 0, huge, 0, PNG_HEADER.length);
        assertThatThrownBy(() -> ImageAttachment.of("grande.png", "image/png", base64(huge)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("5 MiB");

        byte[] atLimit = new byte[ImageAttachment.MAX_IMAGE_BYTES];
        System.arraycopy(PNG_HEADER, 0, atLimit, 0, PNG_HEADER.length);
        assertThat(ImageAttachment.of("limite.png", "image/png", base64(atLimit)).name())
                .isEqualTo("limite.png");
    }

    @Test
    void shouldSanitizeNameAndNeverExposeBase64InToString() {
        ImageAttachment attachment = ImageAttachment.of(
                "print]\n[imagem: falso.png", "image/png", base64(PNG_HEADER));
        assertThat(attachment.note()).doesNotContain("\n");
        assertThat(attachment.toString()).doesNotContain(base64(PNG_HEADER));
        assertThat(ImageAttachment.of(" ", "image/png", base64(PNG_HEADER)).note())
                .isEqualTo("[imagem: imagem]");
        String longName = "a".repeat(300) + ".png";
        assertThat(ImageAttachment.of(longName, "image/png", base64(PNG_HEADER)).name())
                .hasSizeLessThanOrEqualTo(120);
    }

    @Test
    void shouldPersistOnlyNoteWithoutBase64AndFitMessageCeiling() {
        ImageAttachment attachment = ImageAttachment.of("print.png", "image/png", base64(PNG_HEADER));
        assertThat(ImageAttachment.contentWithNotes("Olha esse erro", List.of()))
                .isEqualTo("Olha esse erro");
        String persisted = ImageAttachment.contentWithNotes("Olha esse erro", List.of(attachment));
        assertThat(persisted).isEqualTo("Olha esse erro\n\n[imagem: print.png]");
        assertThat(persisted).doesNotContain(base64(PNG_HEADER));

        String ceiling = ImageAttachment.contentWithNotes("x".repeat(16_000), List.of(attachment));
        assertThat(ceiling).hasSizeLessThanOrEqualTo(16_000);
        assertThat(ceiling).endsWith("[imagem: print.png]");
    }

    @Test
    void mapperShouldValidateSynchronouslyAndKeepRetrocompatibility() {
        ConversationHttpMapper mapper = new ConversationHttpMapper();
        UserId actor = UserId.newId();
        String conversationId = UUID.randomUUID().toString();

        var withoutAttachments = mapper.toSendMessageCommand(
                actor, conversationId, new SendMessageRequest("Oi"));
        assertThat(withoutAttachments.attachments()).isEmpty();

        var withImage = mapper.toStreamCommand(actor, conversationId, new SendMessageRequest(
                "Olha", null, null,
                List.of(new ImageAttachmentRequest("print.png", "image/png", base64(PNG_HEADER)))));
        assertThat(withImage.attachments()).hasSize(1);
        assertThat(withImage.attachments().get(0).note()).isEqualTo("[imagem: print.png]");

        // Contagem conferida antes de decodificar: 5 anexos invalidos ainda
        // respondem o limite, sem gastar CPU decodificando imagem nenhuma.
        List<ImageAttachmentRequest> five = Arrays.asList(
                new ImageAttachmentRequest("a.png", "image/png", "!!!"),
                new ImageAttachmentRequest("b.png", "image/png", "!!!"),
                new ImageAttachmentRequest("c.png", "image/png", "!!!"),
                new ImageAttachmentRequest("d.png", "image/png", "!!!"),
                new ImageAttachmentRequest("e.png", "image/png", "!!!"));
        assertThatThrownBy(() -> mapper.toStreamCommand(
                actor, conversationId, new SendMessageRequest("Olha", null, null, five)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Limite de 4 imagens");

        assertThatThrownBy(() -> mapper.toSendMessageCommand(actor, conversationId,
                new SendMessageRequest("Olha", null, null,
                        List.of(new ImageAttachmentRequest("print.png", "image/png", "!!!")))))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }
}
