package top.egon.cola.archetype.source.light.infrastructure.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import top.egon.cola.archetype.source.light.domain.teaching.service.TeachingEventService;
import top.egon.cola.archetype.source.light.domain.user.service.UserEventService;
import top.egon.cola.archetype.source.light.domain.user.vos.UserEvent;
import top.egon.cola.archetype.source.light.infrastructure.config.LocalAdapterConfiguration;
import top.egon.cola.archetype.source.light.infrastructure.config.RabbitMqConfig;
import top.egon.cola.archetype.source.light.infrastructure.config.TransactionCompletionExecutor;
import top.egon.cola.archetype.source.light.infrastructure.mq.impl.OutboxMqMessageServiceImpl;
import top.egon.cola.archetype.source.light.infrastructure.teaching.service.impl.TeachingEventServiceImpl;
import top.egon.cola.archetype.source.light.infrastructure.user.service.impl.UserEventServiceImpl;
import top.egon.cola.component.outbox.api.TransactionalOutbox;
import top.egon.cola.component.outbox.autoconfigure.OutboxRabbitAutoConfiguration;
import top.egon.cola.component.outbox.autoconfigure.TransactionalOutboxProperties;
import top.egon.cola.component.outbox.delivery.DeliveryContext;
import top.egon.cola.component.outbox.delivery.DeliveryResult;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitDeliveryHandler;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LightRabbitOutboxDeliveryTest {
    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(OutboxRabbitAutoConfiguration.class))
            .withUserConfiguration(LocalAdapterConfiguration.class, TransactionCompletionExecutor.class,
                    RabbitMqConfig.class, OutboxMqMessageServiceImpl.class,
                    UserEventServiceImpl.class, TeachingEventServiceImpl.class)
            .withPropertyValues("app.integrations.rabbitmq.exchange=light.domain", "spring.application.name=light");

    private ApplicationContextRunner brokerEnabled() {
        var connectionFactory = mock(ConnectionFactory.class);
        when(connectionFactory.isPublisherConfirms()).thenReturn(true);
        when(connectionFactory.isPublisherReturns()).thenReturn(true);
        when(rabbitTemplate.getConnectionFactory()).thenReturn(connectionFactory);
        when(rabbitTemplate.isMandatoryFor(any())).thenReturn(true);
        return runner.withBean(RabbitTemplate.class, () -> rabbitTemplate)
                .withBean(ObjectMapper.class, ObjectMapper::new)
                .withBean(TransactionalOutbox.class, () -> mock(TransactionalOutbox.class))
                .withBean(TransactionalOutboxProperties.class, TransactionalOutboxProperties::new)
                .withPropertyValues("app.integrations.rabbitmq.enabled=true",
                        "egon.cola.component.transactional-outbox.rabbitmq.enabled=true");
    }

    @Test
    void disabled_mode_assembles_local_events_without_an_outbox_or_broker() {
        runner.withPropertyValues("app.integrations.rabbitmq.enabled=false").run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(MqMessageService.class)
                    .hasSingleBean(UserEventService.class).hasSingleBean(TeachingEventService.class)
                    .doesNotHaveBean(TransactionalOutbox.class).doesNotHaveBean(RabbitDeliveryHandler.class);
            context.getBean(UserEventService.class).publish(UserEvent.created(42L));
        });
    }

    @Test
    void enabled_mode_assembles_the_native_handler_and_delivers_confirmed_messages() {
        brokerEnabled().run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(MqMessageService.class)
                    .hasSingleBean(UserEventService.class).hasSingleBean(TeachingEventService.class)
                    .hasSingleBean(RabbitDeliveryHandler.class);
            assertThat(context.getBean("mqMessageService")).isInstanceOf(OutboxMqMessageServiceImpl.class);

            doAnswer(invocation -> {
                Message message = invocation.getArgument(2);
                CorrelationData correlation = invocation.getArgument(3);
                assertThat(message.getBody()).isEqualTo("{\"type\":\"user.created\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                assertThat(message.getMessageProperties().getMessageId()).isEqualTo("technical-id");
                assertThat(message.getMessageProperties().getHeaders())
                        .containsEntry("x-egon-cola-tenant-id", "17")
                        .containsEntry("x-egon-cola-event-id", "business-id")
                        .containsEntry("x-egon-cola-schema-version", "v1")
                        .containsEntry("__TypeId__", UserEvent.class.getName());
                correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
                return null;
            }).when(rabbitTemplate).send(eq("light.domain"), eq("user.changed"), any(Message.class), any(CorrelationData.class));

            var handler = context.getBean(RabbitDeliveryHandler.class);
            assertThat(handler.deliver(delivery())).isEqualTo(DeliveryResult.success());
            assertThatThrownBy(() -> handler.validateDestination("user.imported"))
                    .hasMessage("MQ_ROUTE_UNSUPPORTED: user.imported");
        });
    }

    @Test
    void turns_a_broker_connection_failure_into_the_components_retryable_outcome() {
        brokerEnabled().run(context -> {
            doThrow(new AmqpConnectException(new java.net.ConnectException("fixture disconnected")))
                    .when(rabbitTemplate).send(eq("light.domain"), eq("user.changed"), any(Message.class), any(CorrelationData.class));
            assertThat(context.getBean(RabbitDeliveryHandler.class).deliver(delivery()))
                    .isEqualTo(DeliveryResult.retryableFailure("RABBIT_CONNECTION_ERROR", "AmqpConnectException"));
        });
    }

    @Test
    void distinguishes_nack_retry_from_permanent_unroutable_delivery() {
        brokerEnabled().run(context -> {
            doAnswer(invocation -> {
                CorrelationData correlation = invocation.getArgument(3);
                correlation.getFuture().complete(new CorrelationData.Confirm(false, "nack fixture"));
                return null;
            }).doAnswer(invocation -> {
                Message message = invocation.getArgument(2);
                CorrelationData correlation = invocation.getArgument(3);
                correlation.setReturned(new ReturnedMessage(message, 312, "NO_ROUTE", "light.domain", "user.changed"));
                correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
                return null;
            }).when(rabbitTemplate).send(eq("light.domain"), eq("user.changed"), any(Message.class), any(CorrelationData.class));
            var handler = context.getBean(RabbitDeliveryHandler.class);
            assertThat(handler.deliver(delivery())).isEqualTo(DeliveryResult.retryableFailure("RABBIT_NACK", "nack fixture"));
            assertThat(handler.deliver(delivery()))
                    .isEqualTo(DeliveryResult.permanentFailure("RABBIT_UNROUTABLE", "NO_ROUTE"));
        });
    }

    private static DeliveryContext delivery() {
        return new DeliveryContext("technical-id", "rabbitmq", "user.created", "{\"type\":\"user.created\"}",
                "application/json", "v1", Map.of("x-egon-cola-tenant-id", "17", "x-egon-cola-event-id", "business-id",
                "__TypeId__", UserEvent.class.getName()), "trace-42", 1, 3, Instant.now().plusSeconds(10));
    }
}
