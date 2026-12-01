package top.egon.cola.archetype.source.web.domain.user.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Permission kinds with an explicit, stable code. */
public enum PermissionType implements EgonEnum {

    API(0, "API", "api permission"),
    MENU(1, "MENU", "menu permission"),
    ACTION(2, "ACTION", "action permission");

    private final int code;

    private final String externalCode;

    private final String message;

    PermissionType(int code, String externalCode, String message) {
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

    public static PermissionType fromExternalCode(String externalCode) {
        for (PermissionType value : values()) {
            if (value.externalCode.equals(externalCode)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown PermissionType code: " + externalCode);
    }
}
