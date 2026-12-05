package io.github.jvpgjava.creatingj.memory.domain;

import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;

import java.util.UUID;

public record MemoryId(UUID value) {

    public MemoryId {
        if (value == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Identificador de memoria obrigatorio.");
        }
    }

    public static MemoryId random() {
        return new MemoryId(UUID.randomUUID());
    }

    public static MemoryId parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Identificador de memoria obrigatorio.");
        }
        try {
            return new MemoryId(UUID.fromString(raw.trim()));
        } catch (IllegalArgumentException ex) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Identificador de memoria invalido.");
        }
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
