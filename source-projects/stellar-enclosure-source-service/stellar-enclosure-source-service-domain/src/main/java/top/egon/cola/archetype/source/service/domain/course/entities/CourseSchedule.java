package top.egon.cola.archetype.source.service.domain.course.entities;

import top.egon.cola.archetype.source.service.domain.course.enums.CourseScheduleStatus;
import top.egon.cola.archetype.source.service.domain.course.vos.CourseId;
import java.time.Instant;

public final class CourseSchedule {

    private final Long id;
    private final CourseId courseId;
    private final Long classId;
    private final Instant startsAt;
    private final Instant endsAt;
    private final CourseScheduleStatus status;
    private final Long version;

    public CourseSchedule(
            Long id,
            CourseId courseId,
            Long classId,
            Instant startsAt,
            Instant endsAt,
            CourseScheduleStatus status) {
        this(id, courseId, classId, startsAt, endsAt, status, null);
    }

    public CourseSchedule(
            Long id,
            CourseId courseId,
            Long classId,
            Instant startsAt,
            Instant endsAt,
            CourseScheduleStatus status,
            Long version) {
        this.id = id;
        this.courseId = courseId;
        this.classId = classId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.status = status;
        this.version = version;
    }

    public boolean overlaps(Instant candidateStart, Instant candidateEnd) {
        return startsAt.isBefore(candidateEnd) && candidateStart.isBefore(endsAt);
    }

    public Long getId() { return id; }
    public CourseId getCourseId() { return courseId; }
    public Long getClassId() { return classId; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public CourseScheduleStatus getStatus() { return status; }
    public Long getVersion() { return version; }
}
