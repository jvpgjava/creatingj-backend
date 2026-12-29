package io.github.jvpgjava.creatingj.inference.domain;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;

/**
 * Imagem pronta para o provedor, ja validada na borda da conversa.
 * Vira uma parte {@code image_url} com data URI no payload OpenAI-compatible.
 */
public record PromptImage(String mime, String dataBase64) {

    public PromptImage {
        if (mime == null || mime.isBlank() || dataBase64 == null || dataBase64.isBlank()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Imagem do prompt incompleta.");
        }
        mime = mime.trim();
        dataBase64 = dataBase64.trim();
    }

    public String dataUri() {
        return "data:" + mime + ";base64," + dataBase64;
    }

    @Override
    public String toString() {
        return "PromptImage[mime=" + mime + ", base64Chars=" + dataBase64.length() + "]";
    }
}
