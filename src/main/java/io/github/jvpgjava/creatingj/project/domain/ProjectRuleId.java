package io.github.jvpgjava.creatingj.project.domain;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;

import java.util.UUID;

public record ProjectRuleId(UUID value) {

    public ProjectRuleId {
        if (value == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "ProjectRuleId obrigatorio.");
        }
    }

    public static ProjectRuleId random() {
        return new ProjectRuleId(UUID.randomUUID());
    }

    public static ProjectRuleId parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Identificador da regra obrigatorio.");
        }
        try {
            return new ProjectRuleId(UUID.fromString(raw.trim()));
        } catch (IllegalArgumentException ex) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Identificador da regra invalido.");
        }
    }
}
