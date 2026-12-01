package top.egon.cola.archetype.source.light.application.teaching.pojo.command;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public record ScheduleCourseCommand(
        Long schoolClassId,
        Long courseId,
        Instant startsAt,
        Instant endsAt,
        String operatorId,
        String idempotencyKey) {
    public ScheduleCourseCommand {
        startsAt = startsAt == null ? null : startsAt.truncatedTo(ChronoUnit.MICROS);
        endsAt = endsAt == null ? null : endsAt.truncatedTo(ChronoUnit.MICROS);
        if (schoolClassId == null || schoolClassId <= 0
                || courseId == null || courseId <= 0) {
            throw new IllegalArgumentException("course and school class ids must be positive");
        }
    }
}
