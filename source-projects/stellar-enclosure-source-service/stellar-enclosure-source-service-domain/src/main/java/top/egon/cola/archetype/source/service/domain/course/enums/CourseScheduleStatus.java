package top.egon.cola.archetype.source.service.domain.course.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Course schedule lifecycle values with an explicit, stable code. */
public enum CourseScheduleStatus implements EgonEnum {

    SCHEDULED(0, "SCHEDULED", "schedule is planned"),
    CANCELLED(1, "CANCELLED", "schedule is cancelled");

    private final int code;

    private final String externalCode;

    private final String message;

    CourseScheduleStatus(int code, String externalCode, String message) {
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

    public static CourseScheduleStatus fromExternalCode(String externalCode) {
        for (CourseScheduleStatus status : values()) {
            if (status.externalCode.equals(externalCode)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown CourseScheduleStatus code: " + externalCode);
    }
}
