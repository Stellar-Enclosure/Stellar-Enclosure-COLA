package top.egon.cola.archetype.source.light.domain.user.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Lifecycle of a role. */
public enum RoleStatus implements EgonEnum {

    ACTIVE(0, "ACTIVE"),
    DISABLED(1, "DISABLED"),
    ARCHIVED(2, "ARCHIVED");

    private final int code;

    private final String externalCode;

    RoleStatus(int code, String externalCode) {
        this.code = code;
        this.externalCode = externalCode;
    }

    @Override
    public int getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return externalCode;
    }

    public String externalCode() {
        return externalCode;
    }

    public static RoleStatus fromExternalCode(String code) {
        for (RoleStatus status : values()) {
            if (status.externalCode.equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown RoleStatus code: " + code);
    }
}
