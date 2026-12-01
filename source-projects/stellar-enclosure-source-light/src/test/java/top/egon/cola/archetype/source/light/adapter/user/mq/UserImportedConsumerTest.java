package top.egon.cola.archetype.source.light.adapter.user.mq;

import top.egon.cola.archetype.source.light.adapter.user.validators.UserRequestValidator;
import top.egon.cola.archetype.source.light.application.user.pojo.command.CreateUserCommand;
import top.egon.cola.archetype.source.light.adapter.user.pojo.convertor.UserAdapterConvertorImpl;
import top.egon.cola.archetype.source.light.application.user.executor.command.CreateUserCmdExe;
import top.egon.cola.archetype.source.light.application.user.executor.event.UserImportedEventExe;
import top.egon.cola.archetype.source.light.application.user.pojo.convertor.UserApplicationConvertorImpl;
import top.egon.cola.archetype.source.light.facade.user.dto.CreateUserDTO;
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

class UserImportedConsumerTest {
    private static final jakarta.validation.ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

    private final CreateUserCmdExe createUser = mock(CreateUserCmdExe.class);
    private final UserImportedConsumer consumer = new UserImportedConsumer(
            new UserImportedEventExe(createUser, new UserApplicationConvertorImpl()),
            new UserRequestValidator(new ValidationUtils(VALIDATORS.getValidator())),
            new UserAdapterConvertorImpl());

    @AfterAll
    static void closeValidationFactory() {
        VALIDATORS.close();
    }

    @Test
    void maps_message_actor_and_id_to_application_command() {
        consumer.consume(new CreateUserDTO("ext-1", "Mario", "mario@example.com", "actor-1", "message-1"));

        ArgumentCaptor<CreateUserCommand> captor = ArgumentCaptor.forClass(CreateUserCommand.class);
        verify(createUser).execute(captor.capture());
        assertThat(captor.getValue().operatorId()).isEqualTo("actor-1");
        assertThat(captor.getValue().idempotencyKey()).isEqualTo("message-1");
    }

    @Test
    void rejects_missing_operatorId_before_the_application_command() {
        assertThatThrownBy(() -> consumer.consume(new CreateUserDTO("ext-1", "Mario", "mario@example.com", " ", "message-1")))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("operatorId");
        verifyNoInteractions(createUser);
    }
}
