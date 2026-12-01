package top.egon.cola.archetype.source.light.domain.teaching.validators;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import top.egon.cola.archetype.source.light.common.exception.TeachingDomainException;
import top.egon.cola.archetype.source.light.domain.teaching.entities.Course;
import top.egon.cola.archetype.source.light.domain.teaching.entities.SchoolClass;
import top.egon.cola.archetype.source.light.domain.teaching.enums.CourseStatus;
import top.egon.cola.archetype.source.light.domain.teaching.enums.SchoolClassStatus;
import top.egon.cola.archetype.source.light.domain.teaching.vos.CourseScheduleBO;
import top.egon.cola.component.common.core.validation.BaseValidator;
import top.egon.cola.component.common.core.validation.ValidationUtils;

import java.util.Collection;

/** Teaching invariants; the native-constraint facade is inherited from the common base. */
@Slf4j
@RequiredArgsConstructor
public class TeachingDomainValidator extends BaseValidator {

    private final ValidationUtils validationUtils;

    @Override
    protected ValidationUtils getValidationUtils() {
        return validationUtils;
    }

    public static void requireSchedulable(SchoolClass schoolClass, Course course, CourseScheduleBO schedule) {
        if (schoolClass.status() != SchoolClassStatus.ACTIVE) {
            throw new TeachingDomainException("CLASS_NOT_ACTIVE", "School class must be active");
        }
        if (course.status() != CourseStatus.ACTIVE) {
            throw new TeachingDomainException("COURSE_NOT_ACTIVE", "Course must be active");
        }
        if (!course.code().equals(schedule.courseCode())) {
            throw new TeachingDomainException("COURSE_SCHEDULE_MISMATCH", "Schedule must reference the course");
        }
    }

    public static void requireNoOverlap(Collection<CourseScheduleBO> schedules, CourseScheduleBO candidate) {
        if (schedules.stream().anyMatch(candidate::overlaps)) {
            throw new TeachingDomainException("SCHEDULE_OVERLAP", "Course schedule overlaps an existing schedule");
        }
    }

}
