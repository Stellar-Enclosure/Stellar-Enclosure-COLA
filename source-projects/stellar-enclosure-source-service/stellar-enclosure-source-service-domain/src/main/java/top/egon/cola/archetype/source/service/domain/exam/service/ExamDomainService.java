package top.egon.cola.archetype.source.service.domain.exam.service;

import top.egon.cola.archetype.source.service.domain.course.entities.Course;
import top.egon.cola.archetype.source.service.domain.exam.entities.Exam;
import top.egon.cola.archetype.source.service.domain.exam.entities.ExamPaper;
import top.egon.cola.archetype.source.service.domain.exam.vos.ExamId;
import java.time.Instant;
import java.util.Optional;

public interface ExamDomainService {
    Exam createExam(Course course, String title, Instant startsAt, Instant endsAt);
    ExamPaper attachPaper(Exam exam, String title, int totalPoints);
    Exam publishExam(Exam exam, ExamPaper paper);
    Exam save(Exam exam);
    Optional<Exam> findById(ExamId examId);
    ExamPaper savePaper(ExamPaper paper);
    Optional<ExamPaper> findPaperByExamId(ExamId examId);
}
