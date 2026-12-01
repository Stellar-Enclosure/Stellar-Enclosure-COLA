package top.egon.cola.archetype.source.web.domain.teaching.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** School class lifecycle values with an explicit, stable code. */
public enum SchoolClassStatus implements EgonEnum {

    ACTIVE(0, "ACTIVE", "school class is active"),
    ARCHIVED(1, "ARCHIVED", "school class is archived");

    private final int code;

    private final String externalCode;

    private final String message;

    SchoolClassStatus(int code, String externalCode, String message) {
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

    public static SchoolClassStatus fromExternalCode(String externalCode) {
        for (SchoolClassStatus value : values()) {
            if (value.externalCode.equals(externalCode)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown SchoolClassStatus code: " + externalCode);
    }
}
