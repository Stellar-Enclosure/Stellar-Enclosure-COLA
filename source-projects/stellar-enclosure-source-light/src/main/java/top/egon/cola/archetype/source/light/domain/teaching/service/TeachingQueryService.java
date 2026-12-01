package top.egon.cola.archetype.source.light.domain.teaching.service;

import top.egon.cola.archetype.source.light.domain.teaching.vos.CourseCode;
import top.egon.cola.archetype.source.light.domain.teaching.vos.ExternalCourse;

import java.util.Optional;

/** Outbound teaching query capability owned by the domain. */
public interface TeachingQueryService {
    Optional<ExternalCourse> findExternalCourse(CourseCode code);
}
