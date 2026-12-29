package io.github.jvpgjava.creatingj.conversation.domain;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;

import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Imagem anexada a uma mensagem, validada no servidor: tipo declarado
 * conferido pelos magic bytes reais, nunca so pela palavra do cliente.
 * O base64 vive apenas em memoria para a chamada ao provedor; o que se
 * persiste na conversa e somente a nota {@code [imagem: nome]}.
 */
public record ImageAttachment(String name, String mime, String dataBase64) {

    public static final int MAX_ATTACHMENTS_PER_MESSAGE = 4;
    public static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;

    private static final int MAX_ENCODED_CHARS = ((MAX_IMAGE_BYTES + 2) / 3) * 4;
    private static final int MAX_NAME_CHARS = 120;
    private static final int MAX_PERSISTED_CONTENT_CHARS = 16_000;
    private static final Set<String> SUPPORTED_MIMES =
            Set.of("image/png", "image/jpeg", "image/webp", "image/gif");

    public ImageAttachment {
        name = sanitizeName(name);
        mime = normalizeMime(mime);
        dataBase64 = validateAndCanonicalize(name, mime, dataBase64);
    }

    public static ImageAttachment of(String name, String mime, String dataBase64) {
        return new ImageAttachment(name, mime, dataBase64);
    }

    public String note() {
        return "[imagem: " + name + "]";
    }

    /**
     * Conteudo que vai para o historico: texto da pessoa mais uma nota por
     * imagem, sem nenhum base64. Se o texto ja estiver no teto da mensagem,
     * ele e cortado com reticencias para a nota caber, nunca o contrario.
     */
    public static String contentWithNotes(String content, List<ImageAttachment> attachments) {
        String text = content == null ? "" : content;
        if (attachments == null || attachments.isEmpty()) {
            return text;
        }
        String notes = String.join("\n", attachments.stream().map(ImageAttachment::note).toList());
        if (text.isBlank()) {
            return notes;
        }
        String combined = text + "\n\n" + notes;
        if (combined.length() <= MAX_PERSISTED_CONTENT_CHARS) {
            return combined;
        }
        int available = MAX_PERSISTED_CONTENT_CHARS - notes.length() - 3;
        return text.substring(0, Math.max(0, available)) + "…\n\n" + notes;
    }

    @Override
    public String toString() {
        return "ImageAttachment[name=" + name + ", mime=" + mime
                + ", base64Chars=" + dataBase64.length() + "]";
    }

    private static String sanitizeName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "imagem";
        }
        StringBuilder cleaned = new StringBuilder(rawName.length());
        for (int i = 0; i < rawName.length(); i++) {
            char c = rawName.charAt(i);
            cleaned.append(Character.isISOControl(c) || c == '[' || c == ']' ? ' ' : c);
        }
        String name = cleaned.toString().trim().replaceAll("\\s+", " ");
        if (name.isEmpty()) {
            return "imagem";
        }
        return name.length() > MAX_NAME_CHARS ? name.substring(0, MAX_NAME_CHARS).trim() : name;
    }

    private static String normalizeMime(String rawMime) {
        String mime = rawMime == null ? "" : rawMime.trim().toLowerCase(Locale.ROOT);
        if (!SUPPORTED_MIMES.contains(mime)) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR,
                    "Formato de imagem nao suportado. Envie png, jpeg, webp ou gif.");
        }
        return mime;
    }

    private static String validateAndCanonicalize(String name, String mime, String rawDataBase64) {
        if (rawDataBase64 == null || rawDataBase64.isBlank()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR,
                    "Imagem anexada sem dados (" + name + "). Anexe a imagem novamente.");
        }
        String encoded = rawDataBase64.replaceAll("\\s+", "");
        if (encoded.length() > MAX_ENCODED_CHARS) {
            throw tooLarge(name);
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException ex) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR,
                    "Imagem anexada com base64 invalido (" + name + "). Anexe a imagem novamente.", ex);
        }
        if (decoded.length == 0) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR,
                    "Imagem anexada sem dados (" + name + "). Anexe a imagem novamente.");
        }
        if (decoded.length > MAX_IMAGE_BYTES) {
            throw tooLarge(name);
        }
        if (!magicBytesMatch(mime, decoded)) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR,
                    "O conteudo da imagem (" + name + ") nao confere com o tipo declarado (" + mime
                            + "). Envie um png, jpeg, webp ou gif valido.");
        }
        return Base64.getEncoder().encodeToString(decoded);
    }

    private static DomainException tooLarge(String name) {
        return new DomainException(ErrorCode.VALIDATION_ERROR,
                "Imagem anexada grande demais (" + name + "). O limite e 5 MiB por imagem.");
    }

    private static boolean magicBytesMatch(String mime, byte[] data) {
        return switch (mime) {
            case "image/png" -> startsWith(data,
                    new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
            case "image/jpeg" -> startsWith(data, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
            case "image/gif" -> startsWithAscii(data, "GIF87a") || startsWithAscii(data, "GIF89a");
            case "image/webp" -> data.length >= 12
                    && startsWithAscii(data, "RIFF")
                    && asciiAt(data, 8, "WEBP");
            default -> false;
        };
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean startsWithAscii(byte[] data, String prefix) {
        return asciiAt(data, 0, prefix);
    }

    private static boolean asciiAt(byte[] data, int offset, String expected) {
        if (data.length < offset + expected.length()) {
            return false;
        }
        for (int i = 0; i < expected.length(); i++) {
            if (data[offset + i] != (byte) expected.charAt(i)) {
                return false;
            }
        }
        return true;
    }
}
