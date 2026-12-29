package io.github.jvpgjava.creatingj.inference.domain;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;

import java.util.List;

public record PromptMessage(ChatRole role, String content, List<PromptImage> images) {

    public PromptMessage {
        if (role == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Role da mensagem obrigatoria.");
        }
        if (content == null || content.isBlank()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Conteudo da mensagem obrigatorio.");
        }
        images = images == null ? List.of() : List.copyOf(images);
        if (!images.isEmpty() && role != ChatRole.USER) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR,
                    "Somente mensagens do usuario podem carregar imagens.");
        }
    }

    public PromptMessage(ChatRole role, String content) {
        this(role, content, List.of());
    }

    public boolean hasImages() {
        return !images.isEmpty();
    }
}
