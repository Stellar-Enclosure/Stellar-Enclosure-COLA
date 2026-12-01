package top.egon.cola.archetype.source.web.domain.user.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Role lifecycle values with an explicit, stable code. */
public enum RoleStatus implements EgonEnum {

    ACTIVE(0, "ACTIVE", "role is active"),
    ARCHIVED(1, "ARCHIVED", "role is archived");

    private final int code;

    private final String externalCode;

    private final String message;

    RoleStatus(int code, String externalCode, String message) {
        this.code = code;
        this.externalCode = externalCode;
        this.message = message;
    }

    @Override
    public int getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return message;
    }

    public String getExternalCode() {
        return externalCode;
    }

    public static RoleStatus fromExternalCode(String externalCode) {
        for (RoleStatus value : values()) {
            if (value.externalCode.equals(externalCode)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown RoleStatus code: " + externalCode);
    }
}
