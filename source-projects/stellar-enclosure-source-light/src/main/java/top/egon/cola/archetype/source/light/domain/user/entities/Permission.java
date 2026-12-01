package top.egon.cola.archetype.source.light.domain.user.entities;

import top.egon.cola.archetype.source.light.domain.user.enums.PermissionStatus;
import top.egon.cola.archetype.source.light.domain.user.vos.PermissionCode;

import java.util.Objects;

public final class Permission {
    private final PermissionCode code;
    private final String name;
    private final PermissionStatus status;

    public Permission(PermissionCode code, String name, PermissionStatus status) {
        Objects.requireNonNull(code, "code must not be null");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        Objects.requireNonNull(status, "status must not be null");
        this.code = code;
        this.name = name;
        this.status = status;
    }

    public PermissionCode code() {
        return code;
    }

    public String name() {
        return name;
    }

    public PermissionStatus status() {
        return status;
    }
}
