package top.egon.cola.archetype.source.service.domain.exam.service;

import top.egon.cola.archetype.source.service.domain.exam.entities.Exam;
import top.egon.cola.archetype.source.service.domain.exam.entities.ExamPaper;
import top.egon.cola.archetype.source.service.domain.exam.entities.Score;
import top.egon.cola.archetype.source.service.domain.common.Page;
import top.egon.cola.archetype.source.service.domain.exam.vos.ExamId;
import java.util.Optional;

public interface ScoreDomainService {
    Score recordScore(Exam exam, ExamPaper paper,
            Long studentId,
            int points);
    Score save(Score score);
    Optional<Score> findByExamIdAndId(ExamId examId, Long scoreId);
    Optional<Score> findByExamIdAndStudentId(ExamId examId, Long studentId);
    Page<Score> findPageByExamId(ExamId examId, int currentPage, int pageSize);
}
