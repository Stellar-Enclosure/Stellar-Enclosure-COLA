package top.egon.cola.archetype.source.web.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.annotation.RabbitListenerConfigurer;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistrar;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import top.egon.cola.archetype.source.web.domain.service.OrganizationEventService;
import top.egon.cola.archetype.source.web.domain.user.events.RoleAssignedEvent;
import top.egon.cola.archetype.source.web.infrastructure.config.OrganizationLocalFallbackConfig;
import top.egon.cola.archetype.source.web.infrastructure.config.OrganizationRabbitConfig;
import top.egon.cola.archetype.source.web.infrastructure.mq.MqMessageService;
import top.egon.cola.archetype.source.web.infrastructure.mq.MqRouteEnum;
import top.egon.cola.archetype.source.web.infrastructure.mq.OrganizationEventMessage;
import top.egon.cola.archetype.source.web.infrastructure.mq.OrganizationRabbitDeliveryHandler;
import top.egon.cola.archetype.source.web.infrastructure.mq.impl.RabbitMqMessageServiceImpl;
import top.egon.cola.archetype.source.web.infrastructure.service.impl.OrganizationEventServiceImpl;
import top.egon.cola.component.common.core.validation.ValidationUtils;
import top.egon.cola.component.outbox.api.OutboxMessage;
import top.egon.cola.component.outbox.api.OutboxReceipt;
import top.egon.cola.component.outbox.api.TransactionalOutbox;
import top.egon.cola.component.outbox.autoconfigure.OutboxRabbitAutoConfiguration;
import top.egon.cola.component.outbox.autoconfigure.TransactionalOutboxProperties;
import top.egon.cola.component.outbox.common.exception.OutboxTransactionRequiredException;
import top.egon.cola.component.outbox.common.exception.OutboxValidationException;
import top.egon.cola.component.outbox.delivery.DeliveryContext;
import top.egon.cola.component.outbox.delivery.DeliveryHandler;
import top.egon.cola.component.outbox.delivery.DeliveryHandlerRegistry;
import top.egon.cola.component.outbox.delivery.DeliveryResult;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitDestinationResolver;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitTemplateMessagePublisher;
import top.egon.cola.component.outbox.observability.NoopOutboxMetrics;
import top.egon.cola.component.outbox.serialization.JacksonOutboxMessageSerializer;
import top.egon.cola.component.outbox.store.NewOutboxRecord;
import top.egon.cola.component.outbox.store.OutboxStore;
import top.egon.cola.component.outbox.transaction.DefaultTransactionalOutbox;
import top.egon.cola.component.outbox.transaction.OutboxAfterCommitBuffer;
import top.egon.cola.component.outbox.transaction.OutboxTransactionGuard;
import top.egon.cola.component.outbox.validation.OutboxMessageValidator;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class OrganizationRabbitMqContractTest {
    private static final Instant OCCURRED_AT = Instant.parse("2026-07-11T00:00:00Z");
    private static final RoleAssignedEvent EVENT = new RoleAssignedEvent("e-1", 2001L, OCCURRED_AT, "STUDENT");
    private static final OrganizationEventMessage WIRE_EVENT = new OrganizationEventMessage(
            "e-1", "ROLE_ASSIGNED", 2001L, OCCURRED_AT, Map.of("roleCode", "STUDENT"));

    @Test
    void enabledIntegrationKeepsTheTopologyAndBuildsTheNativeOutboxEnvelope() {
        var template = rabbitTemplate();
        var outbox = mock(TransactionalOutbox.class);
        integrationRunner().withPropertyValues("organization.integrations.rabbit.enabled=true",
                        "egon.cola.component.transactional-outbox.rabbitmq.enabled=true")
                .withBean(TransactionalOutbox.class, () -> outbox)
                .withBean(RabbitTemplate.class, () -> template)
                .run(context -> {
                    assertThat(context).hasSingleBean(MqMessageService.class).hasSingleBean(DeliveryHandler.class);
                    assertThat(context.getBean("mqMessageService")).isInstanceOf(RabbitMqMessageServiceImpl.class);
                    assertThat(context.getBean(DeliveryHandler.class)).isInstanceOf(OrganizationRabbitDeliveryHandler.class);
                    OrganizationRabbitConfig config = context.getBean(OrganizationRabbitConfig.class);
                    assertThat(config.commandExchange().getName()).isEqualTo("student.organization.command.v1");
                    assertThat(config.eventExchange().getName()).isEqualTo("student.organization.event.v1");
                    assertThat(config.deadLetterExchange().getName()).isEqualTo("student.organization.dlx.v1");
                    assertThat(config.createUserQueue().getName()).isEqualTo("student.organization.user.create.v1");
                    assertThat(config.createSchoolClassQueue().getName()).isEqualTo("student.organization.school-class.create.v1");
                    assertThatThrownBy(() -> context.getBean(RabbitDestinationResolver.class).resolve("USER_CREATE_COMMAND"))
                            .isInstanceOf(OutboxValidationException.class);

                    var registrar = new RabbitListenerEndpointRegistrar();
                    context.getBean(RabbitListenerConfigurer.class).configureRabbitListeners(registrar);
                    assertThat(registrar.getValidator()).isSameAs(context.getBean(LocalValidatorFactoryBean.class));
                    var converter = context.getBean(MessageConverter.class);
                    var encoded = converter.toMessage(WIRE_EVENT, new MessageProperties());
                    assertThat(encoded.getMessageProperties().getContentType()).isEqualTo("application/json");
                    assertThat(converter.fromMessage(encoded)).isEqualTo(WIRE_EVENT);

                    try (var tenant = MDC.putCloseable("tenantId", "42"); var trace = MDC.putCloseable("traceId", "trace-42")) {
                        context.getBean(OrganizationEventService.class).publish(EVENT);
                    }
                    var captured = ArgumentCaptor.forClass(OutboxMessage.class);
                    verify(outbox).enqueue(captured.capture());
                    var message = captured.getValue();
                    assertThat(message.messageId()).isNull(); // The component assigns a shard-affine ID.
                    assertThat(message.channel()).isEqualTo("rabbitmq");
                    assertThat(message.destination()).isEqualTo("ROLE_ASSIGNED");
                    assertThat(message.schemaVersion()).isEqualTo("v1");
                    assertThat(message.payload()).isEqualTo(WIRE_EVENT);
                    assertThat(message.headers()).containsExactlyInAnyOrderEntriesOf(
                            Map.of("x-egon-cola-event-id", "e-1", "x-egon-cola-tenant-id", "42", "x-egon-cola-trace-id", "trace-42"));
                    assertThat(message.traceId()).isEqualTo("trace-42");
                    verify(template, never()).send(any(), any(), any(), any());
                });
    }

    @Test
    void disabledIntegrationKeepsTheLocalBoundaryWithoutAnOutboxOrRabbitHandler() {
        integrationRunner().withPropertyValues("organization.integrations.rabbit.enabled=false",
                        "egon.cola.component.transactional-outbox.rabbitmq.enabled=false")
                .run(context -> {
                    assertThat(context).hasSingleBean(MqMessageService.class)
                            .doesNotHaveBean(TransactionalOutbox.class).doesNotHaveBean(DeliveryHandler.class);
                    var local = (OrganizationLocalFallbackConfig.LocalMqMessageService) context.getBean(MqMessageService.class);
                    context.getBean(OrganizationEventService.class).publish(EVENT);
                    assertThat(local.publishedMessages()).containsExactly(
                            new OrganizationLocalFallbackConfig.PublishedMessage(MqRouteEnum.ROLE_ASSIGNED, WIRE_EVENT));
                });
    }

    @Test
    void writesTheBusinessAndOutboxRowsOnTheSameTransactionBeforeCommit() {
        try (var fixture = new TransactionFixture(); var tenant = MDC.putCloseable("tenantId", "42")) {
            fixture.transaction.executeWithoutResult(status -> {
                fixture.writeBusinessThenEnqueue();
                assertThat(fixture.count("outbox_event")).isOne();
            });
            assertThat(fixture.count("command_result")).isOne();
            assertThat(fixture.count("outbox_event")).isOne();
            assertThat(fixture.jdbc.queryForObject("select destination from outbox_event", String.class))
                    .isEqualTo("ROLE_ASSIGNED");
            assertThat(fixture.jdbc.queryForObject("select headers from outbox_event", String.class))
                    .contains("\"x-egon-cola-tenant-id\":\"42\"");
        }
    }

    @Test
    void commitsTheBusinessAndOutboxRowsWhenTheRequestTraceExceedsTheOutboxLimit() {
        try (var fixture = new TransactionFixture();
             var tenant = MDC.putCloseable("tenantId", "42");
             var trace = MDC.putCloseable("traceId", "t".repeat(129))) {
            fixture.transaction.executeWithoutResult(status -> fixture.writeBusinessThenEnqueue());
            assertThat(fixture.count("command_result")).isOne();
            assertThat(fixture.count("outbox_event")).isOne();
            assertThat(fixture.jdbc.queryForObject("select headers from outbox_event", String.class))
                    .doesNotContain("x-egon-cola-trace-id");
        }
    }

    @Test
    void rollsBackThePersistedOutboxRowWithTheBusinessRow() {
        try (var fixture = new TransactionFixture(); var tenant = MDC.putCloseable("tenantId", "42")) {
            fixture.transaction.executeWithoutResult(status -> {
                fixture.writeBusinessThenEnqueue();
                assertThat(fixture.count("outbox_event")).isOne();
                status.setRollbackOnly();
            });
            assertThat(fixture.count("command_result")).isZero();
            assertThat(fixture.count("outbox_event")).isZero();
        }
    }

    @Test
    void propagatesStorageFailureToRollBackTheBusinessRowAndRequiresATransaction() {
        try (var fixture = new TransactionFixture(); var tenant = MDC.putCloseable("tenantId", "42")) {
            assertThatThrownBy(() -> fixture.publisher.publish(EVENT))
                    .isInstanceOf(OutboxTransactionRequiredException.class);
            fixture.jdbc.execute("alter table outbox_event add check (destination <> 'ROLE_ASSIGNED')");
            assertThatThrownBy(() -> fixture.transaction.executeWithoutResult(status -> fixture.writeBusinessThenEnqueue()))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThat(fixture.count("command_result")).isZero();
            assertThat(fixture.count("outbox_event")).isZero();
        }
    }

    @Test
    void nativeRabbitDeliveryKeepsTheWireTargetAndReportsConfirmedFailure() throws Exception {
        var registry = new SimpleMeterRegistry();
        Metrics.addRegistry(registry);
        try {
            var failures = registry.counter("organization.event.publish.failures", "eventType", "ROLE_ASSIGNED");
            var config = new OrganizationRabbitConfig();
            var template = rabbitTemplate();
            var wireConverter = new JacksonJsonMessageConverter(OrganizationEventMessage.class.getPackageName());
            var original = wireConverter.toMessage(WIRE_EVENT, new MessageProperties());
            var received = ArgumentCaptor.forClass(Message.class);
            doAnswer(call -> {
                call.<CorrelationData>getArgument(3).getFuture().complete(new CorrelationData.Confirm(true, null));
                return null;
            }).doAnswer(call -> {
                call.<CorrelationData>getArgument(3).getFuture().complete(new CorrelationData.Confirm(false, "broker-nack"));
                return null;
            }).doAnswer(call -> {
                CorrelationData correlation = call.getArgument(3);
                correlation.setReturned(new ReturnedMessage(call.getArgument(2), 312, "NO_ROUTE",
                        MqRouteEnum.EVENT_EXCHANGE, MqRouteEnum.ROLE_ASSIGNED_ROUTING_KEY));
                correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
                return null;
            }).doAnswer(call -> {
                call.<CorrelationData>getArgument(3).getFuture().complete(new CorrelationData.Confirm(false, "broker-nack"));
                return null;
            }).when(template).send(eq(MqRouteEnum.EVENT_EXCHANGE), eq(MqRouteEnum.ROLE_ASSIGNED_ROUTING_KEY),
                    received.capture(), any(CorrelationData.class));
            var nativePublisher = new RabbitTemplateMessagePublisher(template, Clock.fixed(OCCURRED_AT, ZoneOffset.UTC));
            var handler = new OrganizationRabbitDeliveryHandler(
                    config.organizationOutboxDestinations(new TransactionalOutboxProperties()), nativePublisher);
            var payload = new JacksonOutboxMessageSerializer(outboxObjectMapper()).serialize(WIRE_EVENT, "application/json");
            var context = new DeliveryContext("message-1", "rabbitmq", "ROLE_ASSIGNED",
                    payload.text(), "application/json", "v1",
                    Map.of("x-egon-cola-tenant-id", "42", "x-egon-cola-event-id", "e-1"), null, 1, 8, OCCURRED_AT.plusSeconds(10));

            assertThat(handler.deliver(context)).isEqualTo(DeliveryResult.success());
            assertThat(handler.deliver(context)).isEqualTo(DeliveryResult.retryableFailure("RABBIT_NACK", "broker-nack"));
            assertThat(failures.count()).isZero();
            var unroutable = handler.deliver(context);
            assertThat(unroutable.kind()).isEqualTo(DeliveryResult.Kind.PERMANENT_FAILURE);
            assertThat(unroutable.code()).isEqualTo("RABBIT_UNROUTABLE");
            assertThat(failures.count()).isOne();
            var exhausted = new DeliveryContext(context.messageId(), context.channel(), context.destination(),
                    context.payload(), context.contentType(), context.schemaVersion(), context.headers(), context.traceId(),
                    context.maxAttempts(), context.maxAttempts(), context.deadline());
            assertThat(handler.deliver(exhausted)).isEqualTo(DeliveryResult.retryableFailure("RABBIT_NACK", "broker-nack"));
            assertThat(failures.count()).isEqualTo(2);
            var sent = received.getValue();
            assertThat(sent.getBody()).isEqualTo(original.getBody());
            assertThat(wireConverter.fromMessage(sent)).isEqualTo(WIRE_EVENT);
            assertThat(sent.getMessageProperties().getHeaders()).containsEntry("x-egon-cola-tenant-id", "42")
                    .containsEntry("x-egon-cola-schema-version", "v1");
            assertThat(sent.getMessageProperties().getMessageId()).isEqualTo("message-1");
        } finally {
            Metrics.removeRegistry(registry);
            registry.close();
        }
    }

    private static ApplicationContextRunner integrationRunner() {
        return new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(OutboxRabbitAutoConfiguration.class))
                .withUserConfiguration(OrganizationRabbitConfig.class, OrganizationLocalFallbackConfig.class,
                        RabbitMqMessageServiceImpl.class, OrganizationEventServiceImpl.class)
                .withBean(TransactionalOutboxProperties.class)
                .withBean(LocalValidatorFactoryBean.class);
    }

    private static RabbitTemplate rabbitTemplate() {
        var factory = mock(ConnectionFactory.class);
        when(factory.isPublisherConfirms()).thenReturn(true);
        when(factory.isPublisherReturns()).thenReturn(true);
        var template = spy(new RabbitTemplate(factory));
        template.setMandatory(true);
        return template;
    }

    private static ObjectMapper outboxObjectMapper() {
        return new ObjectMapper().findAndRegisterModules().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /** Uses the real enqueue implementation with an H2-backed store fixture on the same connection. */
    private static final class TransactionFixture implements AutoCloseable {
        private final ValidatorFactory validators = Validation.buildDefaultValidatorFactory();
        private final org.springframework.jdbc.datasource.embedded.EmbeddedDatabase dataSource =
                new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).generateUniqueName(true).build();
        private final JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        private final TransactionTemplate transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        private final OrganizationEventService publisher;

        private TransactionFixture() {
            jdbc.execute("create table command_result (id bigint primary key)");
            jdbc.execute("create table outbox_event (message_id varchar(64) primary key, destination varchar(128), headers varchar(1024))");
            var store = mock(OutboxStore.class);
            when(store.prepareGeneratedMessageId("message-1")).thenCallRealMethod();
            when(store.enqueue(any())).thenAnswer(call -> {
                NewOutboxRecord row = call.getArgument(0);
                jdbc.update("insert into outbox_event values (?, ?, ?)", row.messageId(), row.destination(), row.headersJson());
                return new OutboxReceipt(row.messageId(), row.idempotencyKey(), true);
            });
            var mapper = outboxObjectMapper();
            var metrics = new NoopOutboxMetrics();
            var properties = new TransactionalOutboxProperties();
            var destinations = new OrganizationRabbitConfig().organizationOutboxDestinations(properties);
            var handler = new OrganizationRabbitDeliveryHandler(destinations, (target, context) -> {
                throw new AssertionError("enqueue must not contact RabbitMQ");
            });
            var outbox = new DefaultTransactionalOutbox(new OutboxMessageValidator(mapper, 4096, 16, 4096,
                    new ValidationUtils(validators.getValidator())), new JacksonOutboxMessageSerializer(mapper),
                    () -> "message-1", mapper, new OutboxTransactionGuard(dataSource), store,
                    new DeliveryHandlerRegistry(List.of(handler)), new OutboxAfterCommitBuffer(event -> { }, metrics),
                    metrics, properties);
            publisher = new OrganizationEventServiceImpl(new RabbitMqMessageServiceImpl(outbox));
        }

        private void writeBusinessThenEnqueue() {
            jdbc.update("insert into command_result values (?)", EVENT.aggregateId());
            publisher.publish(EVENT);
        }

        private int count(String table) {
            return jdbc.queryForObject("select count(*) from " + table, Integer.class);
        }

        @Override
        public void close() {
            try {
                dataSource.shutdown();
            } finally {
                validators.close();
            }
        }
    }
}
