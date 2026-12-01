package top.egon.cola.archetype.source.light.domain.user.entities;

import top.egon.cola.archetype.source.light.domain.user.enums.RoleStatus;
import top.egon.cola.archetype.source.light.domain.user.vos.RoleCode;

import java.util.Objects;

public final class Role {
    private final RoleCode code;
    private final String name;
    private final RoleStatus status;

    public Role(RoleCode code, String name, RoleStatus status) {
        Objects.requireNonNull(code, "code must not be null");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        Objects.requireNonNull(status, "status must not be null");
        this.code = code;
        this.name = name;
        this.status = status;
    }

    public RoleCode code() {
        return code;
    }

    public String name() {
        return name;
    }

    public RoleStatus status() {
        return status;
    }
}
