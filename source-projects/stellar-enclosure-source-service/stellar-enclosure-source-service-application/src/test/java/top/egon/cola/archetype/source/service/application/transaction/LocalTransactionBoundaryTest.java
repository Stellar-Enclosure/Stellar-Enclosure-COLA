package top.egon.cola.archetype.source.service.application.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.annotation.Transactional;
import top.egon.cola.archetype.source.service.application.course.executor.command.CreateCourseCmdExe;
import top.egon.cola.archetype.source.service.application.course.executor.command.ScheduleCourseCmdExe;
import top.egon.cola.archetype.source.service.application.course.manage.impl.CourseManageImpl;
import top.egon.cola.archetype.source.service.application.course.pojo.command.CreateCourseCommand;
import top.egon.cola.archetype.source.service.application.course.pojo.command.ScheduleCourseCommand;
import top.egon.cola.archetype.source.service.application.exam.executor.command.AttachExamPaperCmdExe;
import top.egon.cola.archetype.source.service.application.exam.executor.command.CreateExamCmdExe;
import top.egon.cola.archetype.source.service.application.exam.executor.command.PublishExamCmdExe;
import top.egon.cola.archetype.source.service.application.exam.executor.command.RecordScoreCmdExe;
import top.egon.cola.archetype.source.service.application.exam.manage.impl.ExamManageImpl;
import top.egon.cola.archetype.source.service.application.exam.manage.impl.ScoreManageImpl;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.AttachExamPaperCommand;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.CreateExamCommand;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.PublishExamCommand;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.RecordScoreCommand;

class LocalTransactionBoundaryTest {

    @Test
    void commandExecutorsOwnWriteTransactions() throws Exception {
        assertCommand(CreateCourseCmdExe.class, CreateCourseCommand.class);
        assertCommand(ScheduleCourseCmdExe.class, ScheduleCourseCommand.class);
        assertCommand(CreateExamCmdExe.class, CreateExamCommand.class);
        assertCommand(AttachExamPaperCmdExe.class, AttachExamPaperCommand.class);
        assertCommand(PublishExamCmdExe.class, PublishExamCommand.class);
        assertCommand(RecordScoreCmdExe.class, RecordScoreCommand.class);
        assertTransaction(RecordScoreCmdExe.class, "executeFromMessage", RecordScoreCommand.class);

        for (Class<?> manage : new Class<?>[]{CourseManageImpl.class, ExamManageImpl.class, ScoreManageImpl.class}) {
            assertThat(manage.isAnnotationPresent(Transactional.class)).isFalse();
            assertThat(Stream.of(manage.getDeclaredMethods()))
                    .noneMatch(method -> method.isAnnotationPresent(Transactional.class));
        }
    }

    private static void assertCommand(Class<?> executor, Class<?> command) throws Exception {
        assertTransaction(executor, "execute", command);
    }

    private static void assertTransaction(Class<?> executor, String method, Class<?> command) throws Exception {
        var annotations = new AnnotationTransactionAttributeSource();
        assertThat(annotations.getTransactionAttribute(executor.getMethod(method, command), executor)).isNotNull();
    }
}
