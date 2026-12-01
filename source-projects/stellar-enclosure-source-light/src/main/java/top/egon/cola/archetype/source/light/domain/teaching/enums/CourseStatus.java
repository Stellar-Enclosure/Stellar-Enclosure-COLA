package top.egon.cola.archetype.source.light.domain.teaching.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Lifecycle of a course. */
public enum CourseStatus implements EgonEnum {

    ACTIVE(0, "ACTIVE"),
    DISABLED(1, "DISABLED");

    private final int code;

    private final String externalCode;

    CourseStatus(int code, String externalCode) {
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

    public static CourseStatus fromExternalCode(String code) {
        for (CourseStatus status : values()) {
            if (status.externalCode.equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown CourseStatus code: " + code);
    }
}
