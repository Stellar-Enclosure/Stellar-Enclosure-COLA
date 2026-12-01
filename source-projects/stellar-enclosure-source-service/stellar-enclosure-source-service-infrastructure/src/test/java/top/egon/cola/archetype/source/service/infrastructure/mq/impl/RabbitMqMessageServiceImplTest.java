package top.egon.cola.archetype.source.service.infrastructure.mq.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.MDC;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.support.TransactionTemplate;
import top.egon.cola.archetype.source.service.infrastructure.course.mq.message.CourseScheduledMessage;
import top.egon.cola.archetype.source.service.infrastructure.mq.MqRouteEnum;
import top.egon.cola.component.common.core.validation.ValidationUtils;
import top.egon.cola.component.outbox.api.OutboxReceipt;
import top.egon.cola.component.outbox.api.UuidOutboxIdGenerator;
import top.egon.cola.component.outbox.autoconfigure.TransactionalOutboxProperties;
import top.egon.cola.component.outbox.common.exception.OutboxTransactionRequiredException;
import top.egon.cola.component.outbox.delivery.DeliveryHandler;
import top.egon.cola.component.outbox.delivery.DeliveryHandlerRegistry;
import top.egon.cola.component.outbox.observability.NoopOutboxMetrics;
import top.egon.cola.component.outbox.serialization.JacksonOutboxMessageSerializer;
import top.egon.cola.component.outbox.store.NewOutboxRecord;
import top.egon.cola.component.outbox.store.OutboxStore;
import top.egon.cola.component.outbox.transaction.DefaultTransactionalOutbox;
import top.egon.cola.component.outbox.transaction.OutboxAfterCommitBuffer;
import top.egon.cola.component.outbox.transaction.OutboxTransactionGuard;
import top.egon.cola.component.outbox.validation.OutboxMessageValidator;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RabbitMqMessageServiceImplTest {

    private final Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
    private final CourseScheduledMessage message = new CourseScheduledMessage(
            3001L, 1001L, 2001L, Instant.EPOCH, Instant.EPOCH.plusSeconds(60));

    @Test
    void commitsBusinessAndOutboxRowsAndPreservesTheExistingWireJson() throws Exception {
        try (var validation = Validation.buildDefaultValidatorFactory();
             var tenant = MDC.putCloseable("tenantId", "41");
             var trace = MDC.putCloseable("traceId", "schedule-trace")) {
            Fixture fixture = new Fixture(new ValidationUtils(validation.getValidator()));
            fixture.transaction.executeWithoutResult(status -> {
                fixture.writeAndPublish();
                assertThat(fixture.rows("business_schedule")).isEqualTo(1);
                assertThat(fixture.rows("outbox_record")).isEqualTo(1);
                assertThat(fixture.wakeEvents).isEmpty();
            });
            assertThat(fixture.rows("business_schedule")).isEqualTo(1);
            assertThat(fixture.rows("outbox_record")).isEqualTo(1);
            assertThat(fixture.wakeEvents).hasSize(1);
            assertThat(fixture.jdbc.queryForMap("SELECT * FROM outbox_record")).containsEntry("message_channel", "rabbitmq")
                    .containsEntry("destination", "course-scheduled")
                    .containsEntry("schema_version", "v1")
                    .containsEntry("trace_id", "schedule-trace")
                    .containsEntry("payload", new String(converter.toMessage(message, new MessageProperties()).getBody(),
                            StandardCharsets.UTF_8));
            assertThat(new ObjectMapper().readTree(fixture.jdbc.queryForObject("SELECT headers FROM outbox_record", String.class))
                    .path("x-egon-cola-tenant-id").asText()).isEqualTo("41");
            assertThat(fixture.jdbc.queryForObject("SELECT message_id FROM outbox_record", String.class)).isNotBlank();
        }
    }

    @Test
    void rollsBackBothRowsAndDoesNotWakeDeliveryWhenBusinessAborts() {
        try (var validation = Validation.buildDefaultValidatorFactory(); var tenant = MDC.putCloseable("tenantId", "41")) {
            Fixture fixture = new Fixture(new ValidationUtils(validation.getValidator()));
            fixture.transaction.executeWithoutResult(status -> {
                fixture.writeAndPublish();
                status.setRollbackOnly();
            });
            assertThat(fixture.rows("business_schedule")).isZero();
            assertThat(fixture.rows("outbox_record")).isZero();
            assertThat(fixture.wakeEvents).isEmpty();
        }
    }

    @ParameterizedTest
    @MethodSource("unsupportedTraceIds")
    void omitsUnsupportedOptionalTraceMetadataWithoutRejectingTheEvent(String traceId) throws Exception {
        try (var validation = Validation.buildDefaultValidatorFactory();
             var tenant = MDC.putCloseable("tenantId", "41");
             var trace = MDC.putCloseable("traceId", traceId)) {
            var fixture = new Fixture(new ValidationUtils(validation.getValidator()));
            fixture.transaction.executeWithoutResult(status -> fixture.writeAndPublish());
            assertThat(fixture.rows("business_schedule")).isEqualTo(1);
            assertThat(fixture.jdbc.queryForObject("SELECT trace_id FROM outbox_record", String.class)).isNull();
            assertThat(new ObjectMapper().readTree(fixture.jdbc.queryForObject("SELECT headers FROM outbox_record", String.class))
                    .has("x-egon-cola-trace-id")).isFalse();
        }
    }

    private static Stream<String> unsupportedTraceIds() {
        return Stream.of(" ", "t".repeat(129));
    }

    @Test
    void marksTheBusinessTransactionRollbackOnlyWhenTheOutboxInsertFails() {
        try (var validation = Validation.buildDefaultValidatorFactory(); var tenant = MDC.putCloseable("tenantId", "41")) {
            Fixture fixture = new Fixture(new ValidationUtils(validation.getValidator()));
            fixture.jdbc.execute("ALTER TABLE outbox_record ADD CONSTRAINT reject_event CHECK (destination <> 'course-scheduled')");
            assertThatThrownBy(() -> fixture.transaction.executeWithoutResult(status ->
                    assertThatThrownBy(fixture::writeAndPublish).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class)))
                    .isInstanceOf(UnexpectedRollbackException.class);
            assertThat(fixture.rows("business_schedule")).isZero();
            assertThat(fixture.rows("outbox_record")).isZero();
        }
    }

    @Test
    void requiresTheSelectedBusinessTransactionBeforeWritingTheOutbox() {
        try (var validation = Validation.buildDefaultValidatorFactory(); var tenant = MDC.putCloseable("tenantId", "41")) {
            Fixture fixture = new Fixture(new ValidationUtils(validation.getValidator()));
            assertThatThrownBy(() -> fixture.service.publish(MqRouteEnum.COURSE_SCHEDULED, message))
                    .isInstanceOf(OutboxTransactionRequiredException.class);
            assertThat(fixture.rows("outbox_record")).isZero();
        }
    }

    @Test
    void rejectsMismatchedAndConsumedOnlyRoutesAtTheExistingBoundary() {
        var outbox = mock(top.egon.cola.component.outbox.api.TransactionalOutbox.class);
        var service = new RabbitMqMessageServiceImpl(outbox, converter);
        assertThatThrownBy(() -> service.publish(MqRouteEnum.COURSE_SCHEDULED, "not-a-message"))
                .isInstanceOf(IllegalStateException.class).hasMessageStartingWith("MQ_ROUTE_REJECTED: COURSE_SCHEDULED");
        assertThatThrownBy(() -> service.publish(MqRouteEnum.SCORE_COMMAND, message))
                .isInstanceOf(IllegalStateException.class).hasMessageStartingWith("MQ_ROUTE_REJECTED: SCORE_COMMAND");
        verify(outbox, never()).enqueue(any());
    }

    /** The production enqueue and transaction guard run against an H2-backed store fixture on the business DataSource. */
    private final class Fixture {
        private final DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE", "sa", "");
        private final JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        private final TransactionTemplate transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        private final List<Object> wakeEvents = new ArrayList<>();
        private final RabbitMqMessageServiceImpl service;

        private Fixture(ValidationUtils validation) {
            jdbc.execute("CREATE TABLE business_schedule (id bigint PRIMARY KEY)");
            jdbc.execute("""
                    CREATE TABLE outbox_record (message_id varchar(64) PRIMARY KEY, message_channel varchar(64),
                        destination varchar(64), schema_version varchar(32), trace_id varchar(128),
                        headers varchar(1024), payload varchar(4096))
                    """);
            var mapper = new ObjectMapper();
            var handler = mock(DeliveryHandler.class);
            when(handler.channel()).thenReturn("rabbitmq");
            var store = mock(OutboxStore.class);
            when(store.prepareGeneratedMessageId(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(store.enqueue(any())).thenAnswer(invocation -> {
                NewOutboxRecord event = invocation.getArgument(0);
                jdbc.update("INSERT INTO outbox_record VALUES (?, ?, ?, ?, ?, ?, ?)", event.messageId(),
                        event.channel(), event.destination(), event.schemaVersion(), event.traceId(),
                        event.headersJson(), event.payload());
                return new OutboxReceipt(event.messageId(), event.idempotencyKey(), true);
            });
            var metrics = new NoopOutboxMetrics();
            var outbox = new DefaultTransactionalOutbox(new OutboxMessageValidator(mapper, 4096, 8, 1024, validation),
                    new JacksonOutboxMessageSerializer(mapper), new UuidOutboxIdGenerator(), mapper,
                    new OutboxTransactionGuard(dataSource), store, new DeliveryHandlerRegistry(List.of(handler)),
                    new OutboxAfterCommitBuffer(wakeEvents::add, metrics), metrics, new TransactionalOutboxProperties());
            service = new RabbitMqMessageServiceImpl(outbox, converter);
        }

        private void writeAndPublish() {
            jdbc.update("INSERT INTO business_schedule (id) VALUES (?)", message.scheduleId());
            service.publish(MqRouteEnum.COURSE_SCHEDULED, message);
        }

        private int rows(String table) {
            return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
        }
    }
}
