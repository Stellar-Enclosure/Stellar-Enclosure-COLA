package top.egon.cola.archetype.source.light.infrastructure.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import top.egon.cola.archetype.source.light.application.user.executor.command.CreateUserCmdExe;
import top.egon.cola.archetype.source.light.application.user.pojo.command.CreateUserCommand;
import top.egon.cola.archetype.source.light.application.user.pojo.convertor.UserApplicationConvertor;
import top.egon.cola.archetype.source.light.application.user.pojo.result.UserResult;
import top.egon.cola.archetype.source.light.domain.user.entities.User;
import top.egon.cola.archetype.source.light.domain.user.enums.UserStatus;
import top.egon.cola.archetype.source.light.domain.user.service.UserDomainService;
import top.egon.cola.archetype.source.light.domain.user.vos.ExternalUser;
import top.egon.cola.archetype.source.light.domain.user.vos.UserEvent;
import top.egon.cola.archetype.source.light.domain.user.vos.UserId;
import top.egon.cola.archetype.source.light.infrastructure.mq.impl.OutboxMqMessageServiceImpl;
import top.egon.cola.archetype.source.light.infrastructure.user.service.impl.UserEventServiceImpl;
import top.egon.cola.component.common.core.validation.ValidationUtils;
import top.egon.cola.component.outbox.api.OutboxReceipt;
import top.egon.cola.component.outbox.autoconfigure.TransactionalOutboxProperties;
import top.egon.cola.component.outbox.common.exception.OutboxTransactionRequiredException;
import top.egon.cola.component.outbox.delivery.DeliveryHandlerRegistry;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitDeliveryHandler;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitDeliveryTarget;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitPublishOutcome;
import top.egon.cola.component.outbox.observability.NoopOutboxMetrics;
import top.egon.cola.component.outbox.serialization.JacksonOutboxMessageSerializer;
import top.egon.cola.component.outbox.store.NewOutboxRecord;
import top.egon.cola.component.outbox.store.OutboxStore;
import top.egon.cola.component.outbox.transaction.DefaultTransactionalOutbox;
import top.egon.cola.component.outbox.transaction.OutboxAfterCommitBuffer;
import top.egon.cola.component.outbox.transaction.OutboxTransactionGuard;
import top.egon.cola.component.outbox.validation.OutboxMessageValidator;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Uses the real producer and Outbox transaction guard with transaction-bound H2 fixture tables. */
class LightOutboxTransactionTest {
    private static final CreateUserCommand COMMAND =
            new CreateUserCommand("external-42", "Ada", "ada@example.test", "operator", "request-42");

    private final DriverManagerDataSource dataSource = new DriverManagerDataSource(
            "jdbc:h2:mem:light-outbox-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
    private final JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    private final TransactionTemplate transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();
    private final OutboxStore fixtureStore = mock(OutboxStore.class);
    private final OutboxMqMessageServiceImpl publisher = new OutboxMqMessageServiceImpl(realOutbox());
    private final CreateUserCmdExe createUser = createUserCommand();

    @BeforeEach
    void prepare() {
        MDC.put("tenantId", "17");
        MDC.put("traceId", "trace-42");
        jdbc.execute("create table fixture_users (id bigint primary key, name varchar(120))");
        jdbc.execute("""
                create table fixture_outbox (
                    message_id varchar(64) primary key, destination varchar(256), schema_version varchar(32),
                    payload character large object, headers_json character large object, trace_id varchar(128))
                """);
        when(fixtureStore.prepareGeneratedMessageId(any())).thenCallRealMethod();
        when(fixtureStore.enqueue(any())).thenAnswer(invocation -> {
            NewOutboxRecord row = invocation.getArgument(0);
            jdbc.update("insert into fixture_outbox values (?, ?, ?, ?, ?, ?)", row.messageId(), row.destination(),
                    row.schemaVersion(), row.payload(), row.headersJson(), row.traceId());
            return new OutboxReceipt(row.messageId(), row.idempotencyKey(), true);
        });
    }

    @AfterEach
    void closeFixture() {
        MDC.remove("tenantId");
        MDC.remove("traceId");
        validatorFactory.close();
        jdbc.execute("SHUTDOWN");
    }

    @Test
    void commits_the_user_and_its_existing_event_wire_carrier_together() throws Exception {
        assertThat(createUser.execute(COMMAND).id()).isEqualTo(42L);
        assertRowCounts(1);
        var row = jdbc.queryForMap("select * from fixture_outbox");
        assertThat(row).containsEntry("DESTINATION", "user.created")
                .containsEntry("SCHEMA_VERSION", "v1").containsEntry("TRACE_ID", "trace-42");
        var payload = mapper.readTree(jdbc.queryForObject("select payload from fixture_outbox", String.class));
        var headers = mapper.readTree(jdbc.queryForObject("select headers_json from fixture_outbox", String.class));
        assertThat(payload.get("type").asText()).isEqualTo("user.created");
        assertThat(payload.get("schemaVersion").asText()).isEqualTo("v1");
        assertThat(java.time.Instant.parse(payload.get("occurredAt").asText())).isNotNull();
        assertThat(payload.get("aggregateId").asLong()).isEqualTo(42);
        assertThat(headers.get("x-egon-cola-event-id").asText()).isEqualTo(payload.get("eventId").asText());
        assertThat(headers.get("x-egon-cola-tenant-id").asText()).isEqualTo("17");
        assertThat(headers.get("__TypeId__").asText()).isEqualTo(UserEvent.class.getName());
        assertThat(row.get("MESSAGE_ID")).isNotEqualTo(payload.get("eventId").asText());
    }

    @Test
    void rolls_back_both_rows_when_the_transaction_rolls_back_after_enqueue() {
        transaction.executeWithoutResult(status -> {
            createUser.execute(COMMAND);
            assertRowCounts(1);
            status.setRollbackOnly();
        });
        assertRowCounts(0);
    }

    @Test
    void propagates_an_enqueue_write_failure_and_rolls_back_the_user() {
        jdbc.execute("alter table fixture_outbox add check (destination <> 'user.created')");
        assertThatThrownBy(() -> createUser.execute(COMMAND)).isInstanceOf(DataIntegrityViolationException.class);
        assertRowCounts(0);
    }

    @Test
    void an_oversized_optional_trace_does_not_cancel_the_business_write() throws Exception {
        MDC.put("traceId", "t".repeat(129));
        createUser.execute(COMMAND);
        assertRowCounts(1);
        assertThat(jdbc.queryForObject("select trace_id from fixture_outbox", String.class)).isNull();
        var headers = mapper.readTree(jdbc.queryForObject("select headers_json from fixture_outbox", String.class));
        assertThat(headers.has("x-egon-cola-trace-id")).isFalse();
    }

    @Test
    void rejects_an_event_without_the_selected_transaction() {
        var event = UserEvent.created(42L);
        assertThatThrownBy(() -> publisher.publish(MqRouteEnum.USER_CHANGED, event, event.eventId().toString()))
                .isInstanceOf(OutboxTransactionRequiredException.class);
        assertRowCounts(0);
    }

    private void assertRowCounts(int count) {
        assertThat(jdbc.queryForObject("select count(*) from fixture_users", Integer.class)).isEqualTo(count);
        assertThat(jdbc.queryForObject("select count(*) from fixture_outbox", Integer.class)).isEqualTo(count);
    }

    private DefaultTransactionalOutbox realOutbox() {
        var properties = new TransactionalOutboxProperties();
        var metrics = new NoopOutboxMetrics();
        var validator = new OutboxMessageValidator(mapper, 32_768, 32, 8192,
                new ValidationUtils(validatorFactory.getValidator()));
        var handler = new RabbitDeliveryHandler(
                destination -> new RabbitDeliveryTarget("light.domain",
                        MqRouteEnum.resolveProducer(destination).getRoutingKey(), true, Duration.ofSeconds(5), Map.of()),
                (target, context) -> RabbitPublishOutcome.ack());
        return new DefaultTransactionalOutbox(validator, new JacksonOutboxMessageSerializer(mapper),
                () -> "technical-fixture-id", mapper, new OutboxTransactionGuard(dataSource), fixtureStore,
                new DeliveryHandlerRegistry(List.of(handler)), new OutboxAfterCommitBuffer(event -> { }, metrics),
                metrics, properties);
    }

    private CreateUserCmdExe createUserCommand() {
        var users = mock(UserDomainService.class);
        var user = new User(new UserId(42L), COMMAND.externalId(), COMMAND.name(), COMMAND.email(), UserStatus.ACTIVE);
        when(users.createUser(COMMAND.externalId(), COMMAND.name(), COMMAND.email())).thenReturn(user);
        when(users.save(user)).thenAnswer(invocation -> {
            jdbc.update("insert into fixture_users values (?, ?)", user.id().value(), user.name());
            return user;
        });
        var convertor = mock(UserApplicationConvertor.class);
        when(convertor.toTarget(user))
                .thenReturn(new UserResult(user.id().value(), user.name(), user.email(), "ACTIVE"));
        return new CreateUserCmdExe(users, externalId -> Optional.of(new ExternalUser(externalId, user.name())),
                new UserEventServiceImpl(publisher), key -> true, convertor, transaction);
    }
}
