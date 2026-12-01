package top.egon.cola.archetype.source.light.adapter.teaching.mq;

import top.egon.cola.archetype.source.light.adapter.teaching.validators.TeachingRequestValidator;
import top.egon.cola.archetype.source.light.application.teaching.pojo.command.CreateCourseCommand;
import top.egon.cola.archetype.source.light.adapter.teaching.pojo.convertor.TeachingAdapterConvertorImpl;
import top.egon.cola.archetype.source.light.application.teaching.executor.command.CreateCourseCmdExe;
import top.egon.cola.archetype.source.light.application.teaching.executor.event.CourseImportedEventExe;
import top.egon.cola.archetype.source.light.application.teaching.pojo.convertor.TeachingApplicationConvertorImpl;
import top.egon.cola.archetype.source.light.facade.teaching.dto.CreateCourseDTO;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import top.egon.cola.component.common.core.validation.ValidationUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class CourseImportedConsumerTest {
    private static final jakarta.validation.ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

    private final CreateCourseCmdExe createCourse = mock(CreateCourseCmdExe.class);
    private final CourseImportedConsumer consumer = new CourseImportedConsumer(
            new CourseImportedEventExe(createCourse, new TeachingApplicationConvertorImpl()),
            new TeachingRequestValidator(new ValidationUtils(VALIDATORS.getValidator())),
            new TeachingAdapterConvertorImpl());

    @AfterAll
    static void closeValidationFactory() {
        VALIDATORS.close();
    }

    @Test
    void maps_actor_and_message_id() {
        consumer.consume(new CreateCourseDTO("MATH", "Math", "actor-1", "message-1"));
        ArgumentCaptor<CreateCourseCommand> captor = ArgumentCaptor.forClass(CreateCourseCommand.class);
        verify(createCourse).execute(captor.capture());
        assertThat(captor.getValue().operatorId()).isEqualTo("actor-1");
        assertThat(captor.getValue().idempotencyKey()).isEqualTo("message-1");
    }

    @Test
    void rejects_missing_requestId_before_the_application_command() {
        assertThatThrownBy(() -> consumer.consume(new CreateCourseDTO("MATH", "Math", "actor-1", " ")))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("requestId");
        verifyNoInteractions(createCourse);
    }
}
