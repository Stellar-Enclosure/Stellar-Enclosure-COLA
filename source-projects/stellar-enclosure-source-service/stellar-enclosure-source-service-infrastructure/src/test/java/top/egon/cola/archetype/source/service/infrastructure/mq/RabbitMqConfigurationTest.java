package top.egon.cola.archetype.source.service.infrastructure.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import top.egon.cola.archetype.source.service.domain.course.service.CourseEventService;
import top.egon.cola.archetype.source.service.domain.exam.service.ExamEventService;
import top.egon.cola.archetype.source.service.infrastructure.course.mq.message.CourseScheduledMessage;
import top.egon.cola.archetype.source.service.infrastructure.course.service.impl.CourseEventServiceImpl;
import top.egon.cola.archetype.source.service.infrastructure.exam.service.impl.ExamEventServiceImpl;
import top.egon.cola.archetype.source.service.infrastructure.config.LocalAdapterConfiguration;
import top.egon.cola.archetype.source.service.infrastructure.config.RabbitMqConfiguration;
import top.egon.cola.archetype.source.service.infrastructure.mq.impl.RabbitMqMessageServiceImpl;
import top.egon.cola.component.outbox.api.TransactionalOutbox;
import top.egon.cola.component.outbox.autoconfigure.OutboxRabbitAutoConfiguration;
import top.egon.cola.component.outbox.autoconfigure.OutboxStateMachineAutoConfiguration;
import top.egon.cola.component.outbox.autoconfigure.TransactionalOutboxAutoConfiguration;
import top.egon.cola.component.outbox.delivery.DeliveryContext;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitDeliveryHandler;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitDestinationResolver;
import top.egon.cola.component.outbox.store.OutboxStore;

import javax.sql.DataSource;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The broker topology and the single outbound boundary both come from the declared route table. */
class RabbitMqConfigurationTest {

    private final DriverManagerDataSource dataSource = new DriverManagerDataSource("jdbc:h2:mem:service-outbox-wiring", "sa", "");
    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TransactionalOutboxAutoConfiguration.class,
                    OutboxStateMachineAutoConfiguration.class, OutboxRabbitAutoConfiguration.class))
            .withBean("dataSource", DataSource.class, () -> dataSource)
            .withBean("transactionManager", DataSourceTransactionManager.class, () -> new DataSourceTransactionManager(dataSource))
            .withBean("egonColaMybatisPlusClock", Clock.class, Clock::systemUTC)
            .withBean("outboxStore", OutboxStore.class, () -> mock(OutboxStore.class))
            .withBean(ObjectMapper.class, ObjectMapper::new)
            .withBean(RabbitTemplate.class, () -> rabbitTemplate)
            .withPropertyValues(
                    "app.integrations.rabbitmq.exchange=evaluation.events",
                    "app.integrations.rabbitmq.score-command-queue=evaluation.score.command",
                    "app.integrations.rabbitmq.score-command-routing-key=score.command",
                    "app.integrations.rabbitmq.course-scheduled-routing-key=course.scheduled",
                    "app.integrations.rabbitmq.exam-published-routing-key=exam.published",
                    "app.integrations.rabbitmq.score-recorded-routing-key=score.recorded",
                    "egon.cola.component.transactional-outbox.enabled=${app.integrations.rabbitmq.enabled:false}",
                    "egon.cola.component.transactional-outbox.rabbitmq.enabled=${app.integrations.rabbitmq.enabled:false}",
                    "egon.cola.component.transactional-outbox.storage.validate-schema=false",
                    "egon.cola.component.transactional-outbox.polling.enabled=false",
                    "egon.cola.component.transactional-outbox.dispatch.consumption-enabled=false")
            .withUserConfiguration(LocalAdapterConfiguration.class, RabbitMqConfiguration.class,
                    RabbitMqMessageServiceImpl.class, CourseEventServiceImpl.class, ExamEventServiceImpl.class);

    @Test
    void shouldCreateBasicTopologyAndTheRabbitBoundaryWithoutBrokerConnection() {
        enableConfirmingRabbitTemplate();
        contextRunner.withPropertyValues("app.integrations.rabbitmq.enabled=true")
                .run(context -> {
                    assertThat(context).hasSingleBean(TopicExchange.class);
                    assertThat(context).hasSingleBean(Queue.class);
                    assertThat(context).hasSingleBean(Binding.class);
                    assertThat(context).hasSingleBean(MessageConverter.class);
                    assertThat(context).hasSingleBean(MqMessageService.class);
                    assertThat(context).hasSingleBean(CourseEventService.class);
                    assertThat(context).hasSingleBean(ExamEventService.class);
                    assertThat(context).hasSingleBean(TransactionalOutbox.class);
                    assertThat(context).hasSingleBean(RabbitDeliveryHandler.class);
                    assertThat(context.getBean("mqMessageService")).isInstanceOf(RabbitMqMessageServiceImpl.class);
                    var resolver = context.getBean(RabbitDestinationResolver.class);
                    assertThat(resolver.resolve("course-scheduled").routingKey()).isEqualTo("course.scheduled");
                    assertThat(resolver.resolve("exam-published").routingKey()).isEqualTo("exam.published");
                    assertThat(resolver.resolve("score-recorded").routingKey()).isEqualTo("score.recorded");
                    assertThatThrownBy(() -> resolver.resolve("score-command"))
                            .isInstanceOf(top.egon.cola.component.outbox.common.exception.OutboxValidationException.class);
                });
    }

    @Test
    void shouldKeepTheSameMqBoundaryOnABrokerFreeProfile() {
        contextRunner.withPropertyValues("app.integrations.rabbitmq.enabled=false")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(TopicExchange.class);
                    assertThat(context).doesNotHaveBean(TransactionalOutbox.class);
                    assertThat(context).doesNotHaveBean(RabbitDeliveryHandler.class);
                    assertThat(context).hasSingleBean(MqMessageService.class);
                    assertThat(context).hasBean("mqMessageService");
                });
    }

    @Test
    void usesBrokerConfirmsAndClassifiesNackForTheComponentWorker() {
        enableConfirmingRabbitTemplate();
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(false, "broker rejected"));
            return null;
        }).when(rabbitTemplate).send(eq("evaluation.events"), eq("course.scheduled"), any(Message.class), any(CorrelationData.class));

        contextRunner.withPropertyValues("app.integrations.rabbitmq.enabled=true").run(context -> {
            var handler = context.getBean(RabbitDeliveryHandler.class);
            var delivery = new DeliveryContext("outbox-1", "rabbitmq", "course-scheduled", "{}", "application/json",
                    "v1", Map.of("x-egon-cola-tenant-id", "41"), null, 1, 3, Instant.now().plusSeconds(10));
            assertThat(handler.deliver(delivery)).isEqualTo(top.egon.cola.component.outbox.delivery.DeliveryResult.success());
            assertThat(handler.deliver(delivery)).isEqualTo(top.egon.cola.component.outbox.delivery.DeliveryResult.retryableFailure(
                    "RABBIT_NACK", "broker rejected"));
            verify(rabbitTemplate, org.mockito.Mockito.times(2)).send(eq("evaluation.events"), eq("course.scheduled"),
                    argThat(message -> {
                        var properties = message.getMessageProperties();
                        return "outbox-1".equals(properties.getMessageId())
                                && "41".equals(properties.getHeader("x-egon-cola-tenant-id"))
                                && "v1".equals(properties.getHeader("x-egon-cola-schema-version"))
                                && CourseScheduledMessage.class.getName().equals(properties.getHeader("__TypeId__"));
                    }), any(CorrelationData.class));
        });
    }

    private void enableConfirmingRabbitTemplate() {
        var factory = mock(ConnectionFactory.class);
        when(factory.isPublisherConfirms()).thenReturn(true);
        when(factory.isPublisherReturns()).thenReturn(true);
        when(rabbitTemplate.getConnectionFactory()).thenReturn(factory);
        when(rabbitTemplate.isMandatoryFor(any(Message.class))).thenReturn(true);
    }
}
