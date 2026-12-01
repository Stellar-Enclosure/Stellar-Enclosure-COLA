package top.egon.cola.archetype.source.web.domain.user.entities;

import top.egon.cola.archetype.source.web.domain.user.enums.PermissionStatus;
import top.egon.cola.archetype.source.web.domain.user.enums.PermissionType;
import top.egon.cola.archetype.source.web.domain.user.vos.PermissionCode;

public final class Permission {
    private final Long id;
    private final PermissionCode code;
    private final String name;
    private final PermissionType type;
    private final PermissionStatus status;

    public Permission(Long id, PermissionCode code, String name, PermissionType type, PermissionStatus status) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.status = status;
    }

    public Long id() { return id; }
    public PermissionCode code() { return code; }
    public String name() { return name; }
    public PermissionType type() { return type; }
    public PermissionStatus status() { return status; }
}
