package top.egon.cola.archetype.source.light.domain.user.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Lifecycle of a user. */
public enum UserStatus implements EgonEnum {

    ACTIVE(0, "ACTIVE"),
    DISABLED(1, "DISABLED");

    private final int code;

    private final String externalCode;

    UserStatus(int code, String externalCode) {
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

    public static UserStatus fromExternalCode(String code) {
        for (UserStatus status : values()) {
            if (status.externalCode.equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown UserStatus code: " + code);
    }
}
