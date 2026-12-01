package top.egon.cola.archetype.source.service.domain.exam.enums;

import top.egon.cola.component.common.core.enums.EgonEnum;

/** Score lifecycle values with an explicit, stable code. */
public enum ScoreStatus implements EgonEnum {

    RECORDED(0, "RECORDED", "score is recorded"),
    CANCELLED(1, "CANCELLED", "score is cancelled");

    private final int code;

    private final String externalCode;

    private final String message;

    ScoreStatus(int code, String externalCode, String message) {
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

    public static ScoreStatus fromExternalCode(String externalCode) {
        for (ScoreStatus status : values()) {
            if (status.externalCode.equals(externalCode)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown ScoreStatus code: " + externalCode);
    }
}
