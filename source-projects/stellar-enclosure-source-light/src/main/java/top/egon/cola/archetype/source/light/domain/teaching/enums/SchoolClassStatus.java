package top.egon.cola.archetype.source.light.domain.teaching.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Lifecycle of a school class. */
public enum SchoolClassStatus implements EgonEnum {

    ACTIVE(0, "ACTIVE"),
    ARCHIVED(1, "ARCHIVED");

    private final int code;

    private final String externalCode;

    SchoolClassStatus(int code, String externalCode) {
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

    public static SchoolClassStatus fromExternalCode(String code) {
        for (SchoolClassStatus status : values()) {
            if (status.externalCode.equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown SchoolClassStatus code: " + code);
    }
}
