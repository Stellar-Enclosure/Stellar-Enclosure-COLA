package top.egon.cola.archetype.source.service.infrastructure.mq.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import top.egon.cola.archetype.source.service.infrastructure.mq.MqMessageService;
import top.egon.cola.archetype.source.service.infrastructure.mq.MqRouteEnum;
import top.egon.cola.component.common.mybatis.business.EgonColaTenantIdProvider;
import top.egon.cola.component.outbox.api.OutboxMessage;
import top.egon.cola.component.outbox.api.TransactionalOutbox;

import java.nio.charset.StandardCharsets;

/** Persists the Rabbit delivery intent inside the command transaction. */
@Component("mqMessageService")
@ConditionalOnProperty(prefix = "app.integrations.rabbitmq", name = "enabled", havingValue = "true")
@RequiredArgsConstructor(onConstructor_ = @Autowired)
@Slf4j
public class RabbitMqMessageServiceImpl implements MqMessageService {
    private final TransactionalOutbox transactionalOutbox;

    @Qualifier("rabbitMessageConverter")
    private final MessageConverter rabbitMessageConverter;

    @Override
    public void publish(MqRouteEnum route, Object payload) {
        if (!route.accepts(payload)) {
            throw new IllegalStateException("MQ_ROUTE_REJECTED: " + route.name()
                    + " accepts " + route.getPayloadType() + " on schema " + route.getSchemaVersion());
        }
        // Persist the existing converter's JSON body so AMQP consumers see the same wire representation.
        var wire = rabbitMessageConverter.toMessage(payload, new MessageProperties());
        String traceId = MDC.get("traceId");
        var message = OutboxMessage.builder()
                .channel("rabbitmq")
                .destination(route.outboxDestination())
                .payload(new String(wire.getBody(), StandardCharsets.UTF_8))
                .contentType(wire.getMessageProperties().getContentType())
                .schemaVersion(route.getSchemaVersion())
                .header("x-egon-cola-tenant-id", EgonColaTenantIdProvider.currentTenantId().toString());
        if (traceId != null && !traceId.isBlank() && traceId.length() <= 128) {
            message.traceId(traceId).header("x-egon-cola-trace-id", traceId);
        }
        transactionalOutbox.enqueue(message.build());
    }
}
