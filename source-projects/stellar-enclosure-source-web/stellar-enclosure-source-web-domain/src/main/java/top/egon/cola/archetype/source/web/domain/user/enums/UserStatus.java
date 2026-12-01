package top.egon.cola.archetype.source.web.domain.user.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** User lifecycle values with an explicit, stable code. */
public enum UserStatus implements EgonEnum {

    ACTIVE(0, "ACTIVE", "user is active"),
    DISABLED(1, "DISABLED", "user is disabled");

    private final int code;

    private final String externalCode;

    private final String message;

    UserStatus(int code, String externalCode, String message) {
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

    public static UserStatus fromExternalCode(String externalCode) {
        for (UserStatus value : values()) {
            if (value.externalCode.equals(externalCode)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown UserStatus code: " + externalCode);
    }
}
