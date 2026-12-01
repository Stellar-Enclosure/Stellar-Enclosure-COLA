package top.egon.cola.archetype.source.web.domain.user.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Permission lifecycle values with an explicit, stable code. */
public enum PermissionStatus implements EgonEnum {

    ACTIVE(0, "ACTIVE", "permission is active"),
    INACTIVE(1, "INACTIVE", "permission is inactive");

    private final int code;

    private final String externalCode;

    private final String message;

    PermissionStatus(int code, String externalCode, String message) {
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

    public static PermissionStatus fromExternalCode(String externalCode) {
        for (PermissionStatus value : values()) {
            if (value.externalCode.equals(externalCode)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown PermissionStatus code: " + externalCode);
    }
}
