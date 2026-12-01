package top.egon.cola.archetype.source.light.domain.teaching.entities;

import top.egon.cola.archetype.source.light.domain.teaching.enums.SchoolClassStatus;
import top.egon.cola.archetype.source.light.domain.teaching.vos.SchoolClassId;
import top.egon.cola.archetype.source.light.domain.teaching.vos.Semester;

import java.util.Objects;

public final class SchoolClass {
    private final SchoolClassId id;
    private final String name;
    private final Semester semester;
    private final SchoolClassStatus status;

    public SchoolClass(SchoolClassId id, String name, Semester semester, SchoolClassStatus status) {
        Objects.requireNonNull(id, "id must not be null");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        Objects.requireNonNull(semester, "semester must not be null");
        Objects.requireNonNull(status, "status must not be null");
        this.id = id;
        this.name = name;
        this.semester = semester;
        this.status = status;
    }

    public SchoolClassId id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Semester semester() {
        return semester;
    }

    public SchoolClassStatus status() {
        return status;
    }
}
