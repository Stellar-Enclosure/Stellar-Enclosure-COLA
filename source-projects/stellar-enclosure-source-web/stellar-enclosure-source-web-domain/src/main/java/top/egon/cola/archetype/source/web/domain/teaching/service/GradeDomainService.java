package top.egon.cola.archetype.source.web.domain.teaching.service;

import top.egon.cola.archetype.source.web.domain.teaching.entities.Grade;
import top.egon.cola.archetype.source.web.domain.teaching.vos.GradeCode;

import java.util.Optional;

public interface GradeDomainService {
    Grade create(Long gradeId, String code, String name);

    Optional<Grade> findById(Long gradeId);

    Optional<Grade> findByCode(GradeCode code);

    boolean existsByCode(GradeCode code);

    Grade save(Grade grade);
}
