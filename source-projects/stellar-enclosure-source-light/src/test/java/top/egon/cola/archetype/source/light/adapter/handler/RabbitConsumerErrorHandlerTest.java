package top.egon.cola.archetype.source.light.adapter.handler;

import jakarta.validation.ConstraintViolationException;
import java.util.Set;
import top.egon.cola.archetype.source.light.common.exception.UserUseCaseException;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.listener.ListenerExecutionFailedException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RabbitConsumerErrorHandlerTest {
    private final RabbitConsumerErrorHandler handler = new RabbitConsumerErrorHandler();

    @Test
    void rejects_non_retryable_application_failure() {
        ListenerExecutionFailedException failure = new ListenerExecutionFailedException(
                "failed", new UserUseCaseException("INVALID_IMPORT", "Invalid import"));
        assertThatThrownBy(() -> handler.handleError(null, null, null, failure))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void rejects_constraint_violations_without_requeue() {
        ConstraintViolationException violation = new ConstraintViolationException("invalid message", Set.of());
        ListenerExecutionFailedException failure = new ListenerExecutionFailedException("failed", violation);

        assertThatThrownBy(() -> handler.handleError(null, null, null, failure))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class)
                .hasCause(violation);
    }

    @Test
    void rethrows_retryable_infrastructure_failure() {
        ListenerExecutionFailedException failure = new ListenerExecutionFailedException(
                "failed", new IllegalStateException("broker temporarily unavailable"));
        assertThatThrownBy(() -> handler.handleError(null, null, null, failure))
                .isSameAs(failure);
    }
}
