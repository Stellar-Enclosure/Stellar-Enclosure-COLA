package top.egon.cola.archetype.source.web.domain.teaching.entities;

import top.egon.cola.archetype.source.web.domain.teaching.enums.GradeStatus;
import top.egon.cola.archetype.source.web.domain.teaching.vos.GradeCode;

public final class Grade {
    private final Long id;
    private final GradeCode code;
    private final String name;
    private final GradeStatus status;

    public Grade(Long id, GradeCode code, String name, GradeStatus status) {
        this.id = id;
        this.code = code;
        this.name = name == null ? "" : name.trim();
        this.status = status;
    }

    public Long id() { return id; }
    public GradeCode code() { return code; }
    public String name() { return name; }
    public GradeStatus status() { return status; }
}
