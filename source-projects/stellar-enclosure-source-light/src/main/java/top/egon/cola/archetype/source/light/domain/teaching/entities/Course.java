package top.egon.cola.archetype.source.light.domain.teaching.entities;

import top.egon.cola.archetype.source.light.domain.teaching.enums.CourseStatus;
import top.egon.cola.archetype.source.light.domain.teaching.vos.CourseCode;

import java.util.Objects;

public final class Course {
    private final Long id;
    private final CourseCode code;
    private final String name;
    private final CourseStatus status;

    public Course(Long id, CourseCode code, String name, CourseStatus status) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        Objects.requireNonNull(code, "code must not be null");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        Objects.requireNonNull(status, "status must not be null");
        this.id = id;
        this.code = code;
        this.name = name;
        this.status = status;
    }

    public Long id() {
        return id;
    }

    public CourseCode code() {
        return code;
    }

    public String name() {
        return name;
    }

    public CourseStatus status() {
        return status;
    }
}
