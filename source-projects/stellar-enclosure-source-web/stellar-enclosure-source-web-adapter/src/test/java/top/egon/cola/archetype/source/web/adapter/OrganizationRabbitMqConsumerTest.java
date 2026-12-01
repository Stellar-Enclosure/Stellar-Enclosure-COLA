package top.egon.cola.archetype.source.web.adapter;

import top.egon.cola.archetype.source.web.adapter.user.pojo.dto.CreateUserMessage;
import top.egon.cola.archetype.source.web.common.exception.RetryableOrganizationMessageException;
import top.egon.cola.archetype.source.web.adapter.user.mq.UserCreatedConsumer;
import top.egon.cola.archetype.source.web.application.user.pojo.command.CreateUserCommand;
import top.egon.cola.archetype.source.web.application.context.OrganizationRequestContextHolder;
import top.egon.cola.archetype.source.web.common.exception.OrganizationApplicationException;
import top.egon.cola.archetype.source.web.common.enums.OrganizationFailureType;
import top.egon.cola.archetype.source.web.application.user.manage.UserManage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.handler.annotation.support.DefaultMessageHandlerMethodFactory;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.messaging.support.GenericMessage;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import top.egon.cola.archetype.source.web.adapter.teaching.mq.SchoolClassChangedConsumer;
import top.egon.cola.archetype.source.web.adapter.teaching.pojo.dto.CreateSchoolClassMessage;
import top.egon.cola.archetype.source.web.application.teaching.manage.SchoolClassManage;
import top.egon.cola.archetype.source.web.application.teaching.pojo.command.CreateSchoolClassCommand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class OrganizationRabbitMqConsumerTest {

    @AfterEach
    void clearContext() {
        OrganizationRequestContextHolder.clear();
    }

    @Test
    void createUserMessageDelegatesToTheSharedCommand() {
        UserManage userManage = mock(UserManage.class);
        UserCreatedConsumer consumer = new UserCreatedConsumer(userManage);

        consumer.consume(new CreateUserMessage("req-1", "Mario", "mario@example.com"));

        verify(userManage).createUser(new CreateUserCommand("req-1", "Mario", "mario@example.com"));
        assertThat(OrganizationRequestContextHolder.current()).isEmpty();
    }

    @Test
    void duplicateCommandIsAcknowledgedWithoutSecondMutation() {
        UserManage userManage = mock(UserManage.class);
        when(userManage.createUser(any())).thenThrow(new OrganizationApplicationException(
                OrganizationFailureType.CONFLICT, "ORG_CONFLICT", "duplicate"));
        UserCreatedConsumer consumer = new UserCreatedConsumer(userManage);

        assertThatCode(() -> consumer.consume(
                new CreateUserMessage("req-1", "Mario", "mario@example.com"))).doesNotThrowAnyException();
        verify(userManage, times(1)).createUser(any());
    }

    @Test
    void listenerValidatesTrimmedMessagesBeforeDelegation() throws Exception {
        UserManage userManage = mock(UserManage.class);
        SchoolClassManage schoolClassManage = mock(SchoolClassManage.class);
        try (var validator = new LocalValidatorFactoryBean()) {
            validator.afterPropertiesSet();
            var handlerFactory = new DefaultMessageHandlerMethodFactory();
            handlerFactory.setValidator(validator);
            handlerFactory.afterPropertiesSet();
            var user = handlerFactory.createInvocableHandlerMethod(new UserCreatedConsumer(userManage),
                    UserCreatedConsumer.class.getMethod("consume", CreateUserMessage.class));
            var schoolClass = handlerFactory.createInvocableHandlerMethod(new SchoolClassChangedConsumer(schoolClassManage),
                    SchoolClassChangedConsumer.class.getMethod("consume", CreateSchoolClassMessage.class));

            assertThatThrownBy(() -> user.invoke(new GenericMessage<>(
                    new CreateUserMessage("req-1", "Mario", "broken-mail"))))
                    .isInstanceOf(MethodArgumentNotValidException.class);
            assertThatThrownBy(() -> schoolClass.invoke(new GenericMessage<>(
                    new CreateSchoolClassMessage("req-2", "Class A", ""))))
                    .isInstanceOf(MethodArgumentNotValidException.class);
            verifyNoInteractions(userManage, schoolClassManage);

            String maximumLengthName = "X".repeat(120);
            user.invoke(new GenericMessage<>(new CreateUserMessage(
                    "req-3", " " + maximumLengthName + " ", " Mario@Example.com ")));
            schoolClass.invoke(new GenericMessage<>(new CreateSchoolClassMessage(
                    "req-4", " " + maximumLengthName + " ", " grade_a ")));

            verify(userManage).createUser(new CreateUserCommand("req-3", maximumLengthName, "Mario@Example.com"));
            verify(schoolClassManage).createSchoolClass(
                    new CreateSchoolClassCommand("req-4", maximumLengthName, "grade_a"));
        }
    }

    @Test
    void dependencyFailureRemainsRetryable() {
        UserManage userManage = mock(UserManage.class);
        when(userManage.createUser(any())).thenThrow(new OrganizationApplicationException(
                OrganizationFailureType.DEPENDENCY_UNAVAILABLE,
                "ORG_DEPENDENCY_UNAVAILABLE", "db"));
        UserCreatedConsumer consumer = new UserCreatedConsumer(userManage);

        assertThatThrownBy(() -> consumer.consume(
                new CreateUserMessage("req-1", "Mario", "mario@example.com")))
                .isInstanceOf(RetryableOrganizationMessageException.class);
    }
}
