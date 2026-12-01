package top.egon.cola.archetype.source.web.domain.teaching.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Grade lifecycle values with an explicit, stable code. */
public enum GradeStatus implements EgonEnum {

    ACTIVE(0, "ACTIVE", "grade is active"),
    ARCHIVED(1, "ARCHIVED", "grade is archived");

    private final int code;

    private final String externalCode;

    private final String message;

    GradeStatus(int code, String externalCode, String message) {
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

    public static GradeStatus fromExternalCode(String externalCode) {
        for (GradeStatus value : values()) {
            if (value.externalCode.equals(externalCode)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown GradeStatus code: " + externalCode);
    }
}
