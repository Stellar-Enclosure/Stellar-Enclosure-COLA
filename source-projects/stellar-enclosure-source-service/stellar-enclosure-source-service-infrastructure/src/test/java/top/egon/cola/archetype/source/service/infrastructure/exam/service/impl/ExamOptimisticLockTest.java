package top.egon.cola.archetype.source.service.infrastructure.exam.service.impl;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.dao.OptimisticLockingFailureException;
import top.egon.cola.archetype.source.service.domain.exam.validators.ExamDomainValidator;
import top.egon.cola.archetype.source.service.domain.exam.vos.ExamId;
import top.egon.cola.archetype.source.service.infrastructure.exam.converter.ExamConverter;
import top.egon.cola.archetype.source.service.infrastructure.exam.converter.ExamPaperConverter;
import top.egon.cola.archetype.source.service.infrastructure.exam.po.ExamPaperPO;
import top.egon.cola.archetype.source.service.infrastructure.exam.po.ExamPO;
import top.egon.cola.archetype.source.service.infrastructure.exam.repo.ExamPaperRepository;
import top.egon.cola.archetype.source.service.infrastructure.exam.repo.ExamRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class ExamOptimisticLockTest {

    @Test
    void examAndPaperUpdatesUseTheirLoadedVersionsAndReportConflicts() {
        var exams = mock(ExamRepository.class);
        var papers = mock(ExamPaperRepository.class);
        var examId = new ExamId(4001L);
        var service = new ExamDomainServiceImpl(exams, papers, Mappers.getMapper(ExamConverter.class),
                Mappers.getMapper(ExamPaperConverter.class), mock(ExamDomainValidator.class));
        when(exams.getById(examId.value())).thenReturn(ExamPO.builder()
                .id(examId.value()).courseId(1001L).title("Exam").startsAt(Instant.EPOCH)
                .endsAt(Instant.EPOCH.plusSeconds(60)).status("DRAFT").version(2L).build());
        when(papers.selectByExamId(examId.value())).thenReturn(ExamPaperPO.builder()
                .id(5001L).examId(examId.value()).title("Paper").totalPoints(100).status("DRAFT").version(3L).build());
        when(exams.updateById(any())).thenAnswer(invocation -> {
            ExamPO updated = invocation.getArgument(0);
            assertThat(updated.getVersion()).isEqualTo(2L);
            assertThat(updated.getStatus()).isEqualTo("PUBLISHED");
            return false;
        });
        when(papers.updateById(any())).thenAnswer(invocation -> {
            ExamPaperPO updated = invocation.getArgument(0);
            assertThat(updated.getVersion()).isEqualTo(3L);
            assertThat(updated.getStatus()).isEqualTo("PUBLISHED");
            return false;
        });

        var exam = service.findById(examId).orElseThrow();
        var paper = service.findPaperByExamId(examId).orElseThrow();
        service.publishExam(exam, paper);

        assertThatThrownBy(() -> service.save(exam)).isInstanceOf(OptimisticLockingFailureException.class);
        assertThatThrownBy(() -> service.savePaper(paper)).isInstanceOf(OptimisticLockingFailureException.class);
        verify(exams).getById(examId.value());
        verify(exams).updateById(any());
        verify(papers).selectByExamId(examId.value());
        verify(papers).updateById(any());
        verifyNoMoreInteractions(exams, papers);
    }
}
