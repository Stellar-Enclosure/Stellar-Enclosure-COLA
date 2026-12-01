package top.egon.cola.archetype.source.service.starter;

import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import org.mapstruct.factory.Mappers;
import org.springframework.dao.OptimisticLockingFailureException;
import top.egon.cola.archetype.source.service.adapter.course.facade.impl.CourseFacadeImpl;
import top.egon.cola.archetype.source.service.adapter.exam.facade.impl.ScoreFacadeImpl;
import top.egon.cola.archetype.source.service.adapter.handler.GlobalFacadeExceptionHandler;
import top.egon.cola.archetype.source.service.adapter.pojo.convertor.EvaluationFacadeConverter;
import top.egon.cola.archetype.source.service.application.course.manage.CourseManage;
import top.egon.cola.archetype.source.service.application.course.pojo.command.CreateCourseCommand;
import top.egon.cola.archetype.source.service.common.exception.EvaluationDomainException;
import top.egon.cola.archetype.source.service.domain.exam.vos.ExamId;
import top.egon.cola.archetype.source.service.domain.exam.service.ScoreDomainService;
import top.egon.cola.archetype.source.service.application.exam.manage.ExamManage;
import top.egon.cola.archetype.source.service.application.exam.manage.ScoreManage;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.AttachExamPaperCommand;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.CreateExamCommand;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.PublishExamCommand;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.RecordScoreCommand;
import top.egon.cola.archetype.source.service.domain.course.service.OrganizationDirectoryService;
import top.egon.cola.archetype.source.service.domain.course.vos.CourseCode;
import top.egon.cola.archetype.source.service.facade.proto.CreateCourseRpcRequest;
import top.egon.cola.archetype.source.service.facade.proto.GetCourseRpcRequest;
import top.egon.cola.archetype.source.service.facade.proto.PageCourseRpcRequest;
import top.egon.cola.archetype.source.service.facade.proto.RecordScoreRpcRequest;
import top.egon.cola.archetype.source.service.facade.proto.ScheduleCourseRpcRequest;
import top.egon.cola.archetype.source.service.infrastructure.client.organization.OrganizationDirectoryClient;
import top.egon.cola.archetype.source.service.infrastructure.client.organization.impl.LocalOrganizationDirectoryClientImpl;
import top.egon.cola.archetype.source.service.infrastructure.course.service.impl.OrganizationDirectoryServiceImpl;
import top.egon.cola.archetype.source.service.infrastructure.exam.dao.ScoreDAO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ActiveProfiles("test")
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"egon.cola.component.rpc.enabled=false", "egon.cola.component.tianshu.enabled=false"})
class EvaluationExternalFreeContextTest extends top.egon.cola.archetype.source.service.support.PersistenceTestSupport {

    @Autowired private ApplicationContext context;
    @Autowired private org.springframework.transaction.PlatformTransactionManager transactionManager;
    @Autowired private top.egon.cola.archetype.source.service.domain.course.service.CourseDomainService courseDomainService;
    @Autowired private top.egon.cola.archetype.source.service.infrastructure.course.repo.CourseRepository courses;
    @Autowired private Environment environment;
    @Autowired private CourseManage courseManage;
    @Autowired private ScoreManage scoreManage;
    @Autowired private ExamManage examManage;
    @Autowired private ScoreDomainService scoreDomainService;
    @Autowired private OrganizationDirectoryService organizationDirectory;

    @Test
    void staleCourseCannotOverwriteAnUpdateMadeAfterItWasLoaded() {
        try (var tenant = org.slf4j.MDC.putCloseable("tenantId", "41");
             var user = org.slf4j.MDC.putCloseable("userId", "service-test")) {
            new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                var code = new CourseCode("UPDATE_TEST");
                var saved = courseDomainService.save(courseDomainService.createCourse(code, "Before", 2));
                var stale = courseDomainService.findByCode(code).orElseThrow();
                assertThat(stale.getVersion()).isZero();

                saved.setName("After");
                var updated = courseDomainService.save(saved);
                assertThat(updated.getVersion()).isEqualTo(1L);

                stale.setName("Stale");
                assertThatThrownBy(() -> courseDomainService.save(stale))
                        .isInstanceOf(OptimisticLockingFailureException.class);
                assertThat(courses.getById(saved.getId()).getName()).isEqualTo("After");
                assertThat(courses.getById(saved.getId()).getVersion()).isEqualTo(1L);
            });
        }
    }

    @Test
    void validatesBothUseCaseBoundariesAndMapsFailuresThroughTheFacade() {
        var converter = Mappers.getMapper(EvaluationFacadeConverter.class);
        var handler = new GlobalFacadeExceptionHandler();
        var course = new CourseFacadeImpl(courseManage, converter, handler);
        var score = new ScoreFacadeImpl(scoreManage, converter, handler);
        assertThat(course.createCourse(CreateCourseRpcRequest.getDefaultInstance()).getCode())
                .isEqualTo("VALIDATION_FAILED");
        assertThat(course.getCourse(GetCourseRpcRequest.getDefaultInstance()).getCode())
                .isEqualTo("VALIDATION_FAILED");
        assertThat(course.scheduleCourse(ScheduleCourseRpcRequest.getDefaultInstance()).getCode())
                .isEqualTo("VALIDATION_FAILED");
        assertThat(course.pageCourses(PageCourseRpcRequest.newBuilder()
                .setCurrentPage(1).setPageSize(201).build()).getCode()).isEqualTo("VALIDATION_FAILED");
        assertThat(score.recordScore(RecordScoreRpcRequest.newBuilder()
                .setExamId(4001L).setStudentId(6001L).setPoints(101).build()).getCode())
                .isEqualTo("VALIDATION_FAILED");
        assertThatThrownBy(() -> scoreManage.record(new RecordScoreCommand(4001L, 0L, 0)))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void repositoryPersistsThroughTheRealSpringProxyAndIsolatesTenants() {
        try (var tenant = org.slf4j.MDC.putCloseable("tenantId", "41");
             var user = org.slf4j.MDC.putCloseable("userId", "service-test")) {
            var course = new top.egon.cola.archetype.source.service.infrastructure.course.po.CoursePO();
            course.setCode("REPO_TEST");
            course.setName("Repository contract");
            course.setCredit(2);
            course.setStatus("ACTIVE");
            assertThat(courses.save(course)).isTrue();
            assertThat(course.getId()).isPositive();
            assertThat(course.getTenantId()).isEqualTo(41L);
            assertThat(course.getVersion()).isZero();
            assertThat(courses.getById(course.getId()).getName()).isEqualTo("Repository contract");
            assertThat(courses.selectByCode("REPO_TEST")).isNotNull();
            assertThat(courses.getBaseMapper().selectActiveByIds(List.of())).isEmpty();
            var page = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<top.egon.cola.archetype.source.service.infrastructure.course.po.CoursePO>(1, 10);
            assertThat(courses.selectActivePage(page).getRecords()).hasSize(1);
            org.slf4j.MDC.put("tenantId", "42");
            assertThat(courses.getById(course.getId())).isNull();
            assertThat(courses.selectByCode("REPO_TEST")).isNull();
        }
    }

    @Test
    void scoreReplayIsTenantScopedAndConflictingPointsAreRejected() {
        try (var tenant = org.slf4j.MDC.putCloseable("tenantId", "41");
             var user = org.slf4j.MDC.putCloseable("userId", "service-test")) {
            var course = courseManage.create(new CreateCourseCommand("REPLAY", "Score replay", 2));
            var exam = examManage.create(new CreateExamCommand(
                    course.id(), "Exam", Instant.EPOCH, Instant.EPOCH.plusSeconds(60)));
            examManage.attachPaper(new AttachExamPaperCommand(exam.id(), "Paper", 100));
            examManage.publish(new PublishExamCommand(exam.id()));
            var command = new RecordScoreCommand(exam.id(), 6001L, 92);
            var stored = scoreManage.recordFromMessage(command);

            assertThat(scoreManage.recordFromMessage(command)).isEqualTo(stored);
            assertThat(context.getBean(ScoreDAO.class).selectActiveByIds(List.of())).isEmpty();
            assertThatThrownBy(() -> scoreManage.recordFromMessage(new RecordScoreCommand(exam.id(), 6001L, 99)))
                    .isInstanceOf(EvaluationDomainException.class);
            assertThat(scoreDomainService.findByExamIdAndStudentId(new ExamId(exam.id()), 6001L))
                    .get().satisfies(score -> assertThat(score.getPoints().value()).isEqualTo(92));

            org.slf4j.MDC.put("tenantId", "42");
            assertThat(scoreDomainService.findByExamIdAndStudentId(new ExamId(exam.id()), 6001L)).isEmpty();
        }
    }

    @Test
    void shouldAssembleWithoutExternalInfrastructure() {
        assertThat(context.getBean("annotationTemplateExpressionDefaults"))
                .isInstanceOf(org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults.class);
        assertThat(context.containsBean("courseManage")).isTrue();
        assertThat(context.containsBean("evaluationExamManage")).isTrue();
        assertThat(context.containsBean("scoreManage")).isTrue();
        assertThat(context.containsBean("mqMessageService")).isTrue();
        assertThat(context.containsBean("transactionalOutbox")).isFalse();
        assertThat(context.containsBean("rabbitDeliveryHandler")).isFalse();
        assertThat(environment.getProperty("app.integrations.rabbitmq.enabled", Boolean.class))
                .isFalse();
        assertThat(environment.getProperty(
                "app.integrations.rabbitmq.listener-auto-startup", Boolean.class)).isFalse();
        assertThat(environment.getProperty("app.integrations.organization.enabled", Boolean.class))
                .isFalse();
        assertThat(organizationDirectory).isInstanceOf(OrganizationDirectoryServiceImpl.class);
        assertThat(context.getBean("organizationDirectoryClient", OrganizationDirectoryClient.class))
                .isInstanceOf(LocalOrganizationDirectoryClientImpl.class);
        assertThat(context.getBeanNamesForType(OrganizationDirectoryClient.class))
                .containsExactly("organizationDirectoryClient");
    }
}
