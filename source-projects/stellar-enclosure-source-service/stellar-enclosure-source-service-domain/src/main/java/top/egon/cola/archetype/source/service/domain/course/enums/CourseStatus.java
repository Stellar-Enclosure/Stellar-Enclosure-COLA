package top.egon.cola.archetype.source.service.domain.course.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Course lifecycle values with an explicit, stable code. */
public enum CourseStatus implements EgonEnum {

    ACTIVE(0, "ACTIVE", "course is active"),
    INACTIVE(1, "INACTIVE", "course is inactive");

    private final int code;

    private final String externalCode;

    private final String message;

    CourseStatus(int code, String externalCode, String message) {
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

    public static CourseStatus fromExternalCode(String externalCode) {
        for (CourseStatus status : values()) {
            if (status.externalCode.equals(externalCode)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown CourseStatus code: " + externalCode);
    }
}
