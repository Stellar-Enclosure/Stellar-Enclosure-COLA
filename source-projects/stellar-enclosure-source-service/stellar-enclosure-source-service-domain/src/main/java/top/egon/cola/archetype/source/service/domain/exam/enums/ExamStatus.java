package top.egon.cola.archetype.source.service.domain.exam.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Exam lifecycle values with an explicit, stable code. */
public enum ExamStatus implements EgonEnum {

    DRAFT(0, "DRAFT", "exam is a draft"),
    PUBLISHED(1, "PUBLISHED", "exam is published"),
    CLOSED(2, "CLOSED", "exam is closed");

    private final int code;

    private final String externalCode;

    private final String message;

    ExamStatus(int code, String externalCode, String message) {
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

    public static ExamStatus fromExternalCode(String externalCode) {
        for (ExamStatus status : values()) {
            if (status.externalCode.equals(externalCode)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown ExamStatus code: " + externalCode);
    }
}
