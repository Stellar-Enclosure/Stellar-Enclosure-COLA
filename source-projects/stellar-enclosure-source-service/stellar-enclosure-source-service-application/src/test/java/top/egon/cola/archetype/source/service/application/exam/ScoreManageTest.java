package top.egon.cola.archetype.source.service.application.exam;

import top.egon.cola.archetype.source.service.application.exam.pojo.command.RecordScoreCommand;
import top.egon.cola.archetype.source.service.application.exam.pojo.convertor.ExamApplicationConverter;
import top.egon.cola.archetype.source.service.application.exam.manage.impl.ScoreManageImpl;
import org.mapstruct.factory.Mappers;
import top.egon.cola.archetype.source.service.domain.exam.entities.Exam;
import top.egon.cola.archetype.source.service.domain.exam.entities.ExamPaper;
import top.egon.cola.archetype.source.service.domain.exam.entities.Score;
import top.egon.cola.archetype.source.service.domain.exam.enums.ExamPaperStatus;
import top.egon.cola.archetype.source.service.domain.exam.enums.ExamStatus;
import top.egon.cola.archetype.source.service.domain.exam.service.ExamEventService;
import top.egon.cola.archetype.source.service.domain.exam.service.ExamDomainService;
import top.egon.cola.archetype.source.service.domain.exam.service.ScoreDomainService;
import top.egon.cola.archetype.source.service.domain.exam.vos.ExamId;
import top.egon.cola.archetype.source.service.domain.course.vos.CourseId;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import top.egon.cola.archetype.source.service.common.enums.EvaluationDomainErrorCode;
import top.egon.cola.archetype.source.service.common.exception.EvaluationDomainException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScoreManageTest {

    @Test
    void shouldPersistAndPublishRecordedScore() {
        ExamDomainService exams = mock(ExamDomainService.class);
        ScoreDomainService scores = mock(ScoreDomainService.class);
        Exam exam = TestEvaluationModels.publishedExam();
        ExamPaper paper = TestEvaluationModels.publishedPaper();
        when(exams.findById(new ExamId(4001L))).thenReturn(Optional.of(exam));
        when(exams.findPaperByExamId(new ExamId(4001L))).thenReturn(Optional.of(paper));
        when(scores.findByExamIdAndStudentId(new ExamId(4001L), 6001L)).thenReturn(Optional.empty());
        when(scores.recordScore(any(), any(), any(), any(Integer.class)))
                .thenReturn(TestEvaluationModels.recordedScore());
        when(scores.save((Score) any())).thenAnswer(invocation -> invocation.getArgument(0));
        ExamEventService events = mock(ExamEventService.class);
        ScoreManageImpl manage = new ScoreManageImpl(
                exams, scores, events, Mappers.getMapper(ExamApplicationConverter.class));

        var result = manage.record(new RecordScoreCommand(4001L, 6001L, 90));

        assertEquals(7001L, result.id());
        assertEquals(90, result.points());
        verify(scores).save((Score) any());
        verify(events).scoreRecorded(any());
    }

    @Test
    void replaysOnlyTheSameRecordedScoreWithoutAnotherWriteOrEvent() {
        var exams = mock(ExamDomainService.class);
        var scores = mock(ScoreDomainService.class);
        var events = mock(ExamEventService.class);
        var manage = new ScoreManageImpl(exams, scores, events, Mappers.getMapper(ExamApplicationConverter.class));
        var recorded = TestEvaluationModels.recordedScore();
        var same = new RecordScoreCommand(4001L, 6001L, 90);
        when(scores.findByExamIdAndStudentId(recorded.getExamId(), recorded.getStudentId()))
                .thenReturn(Optional.of(recorded));

        assertEquals(recorded.getId(), manage.recordFromMessage(same).id());
        assertThatThrownBy(() -> manage.recordFromMessage(new RecordScoreCommand(4001L, 6001L, 91)))
                .isInstanceOfSatisfying(EvaluationDomainException.class,
                        rejection -> assertEquals(EvaluationDomainErrorCode.SCORE_DUPLICATED, rejection.error()));
        assertThatThrownBy(() -> manage.record(same)).isInstanceOf(EvaluationDomainException.class);

        verify(scores, org.mockito.Mockito.times(3))
                .findByExamIdAndStudentId(recorded.getExamId(), recorded.getStudentId());
        verifyNoMoreInteractions(scores);
        verifyNoInteractions(exams, events);
    }
}
