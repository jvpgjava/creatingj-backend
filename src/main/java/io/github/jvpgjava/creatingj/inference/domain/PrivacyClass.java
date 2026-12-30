package io.github.jvpgjava.creatingj.inference.domain;

/**
 * Postura de privacidade declarada do provedor quanto a treinar com o
 * conteudo enviado. UNKNOWN e tratado como "pode treinar" pelo roteador
 * quando a preferencia e PRIVATE ou o projeto e sensivel: na duvida,
 * nao envia.
 */
public enum PrivacyClass {
    NO_TRAINING,
    MAY_TRAIN,
    UNKNOWN;

    public boolean safeForSensitive() {
        return this == NO_TRAINING;
    }
}
