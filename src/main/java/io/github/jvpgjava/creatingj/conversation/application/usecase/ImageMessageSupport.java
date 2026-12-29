package io.github.jvpgjava.creatingj.conversation.application.usecase;

import io.github.jvpgjava.creatingj.conversation.domain.ImageAttachment;
import io.github.jvpgjava.creatingj.inference.domain.PromptImage;

import java.util.List;

/**
 * Regras compartilhadas das mensagens com imagem, sincronas e em streaming:
 * roteamento para o modelo de visao somente quando ha anexo e conversao
 * para as partes de imagem do prompt.
 */
final class ImageMessageSupport {

    static final String DEFAULT_VISION_MODEL = "qwen/qwen3.5-9b";

    private ImageMessageSupport() {
    }

    static String resolveVisionModel(String configuredVisionModel) {
        return configuredVisionModel == null || configuredVisionModel.isBlank()
                ? DEFAULT_VISION_MODEL
                : configuredVisionModel.trim();
    }

    static String effectiveModelId(
            String conversationModelId, String visionModel, List<ImageAttachment> attachments) {
        return attachments == null || attachments.isEmpty() ? conversationModelId : visionModel;
    }

    static List<PromptImage> toPromptImages(List<ImageAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return List.of();
        }
        return attachments.stream()
                .map(attachment -> new PromptImage(attachment.mime(), attachment.dataBase64()))
                .toList();
    }
}
