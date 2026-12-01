package top.egon.cola.archetype.source.light.infrastructure.mq.impl;

import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import top.egon.cola.archetype.source.light.infrastructure.mq.MqMessageService;
import top.egon.cola.archetype.source.light.infrastructure.mq.MqRouteEnum;
import top.egon.cola.component.common.mybatis.business.EgonColaTenantIdProvider;
import top.egon.cola.component.outbox.api.OutboxMessage;
import top.egon.cola.component.outbox.api.TransactionalOutbox;

/** Persists the event intent in the caller's business transaction. */
@Component("mqMessageService")
@ConditionalOnProperty(name = "app.integrations.rabbitmq.enabled", havingValue = "true")
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class OutboxMqMessageServiceImpl implements MqMessageService {
    private final TransactionalOutbox transactionalOutbox;

    @Override
    public void publish(MqRouteEnum route, Object payload, String eventId) {
        route.requireOutboundPayload(payload);
        var message = OutboxMessage.builder()
                .channel("rabbitmq")
                .destination(route.getEventType())
                .schemaVersion(route.getSchemaVersion())
                .payload(payload)
                .header("__TypeId__", route.getPayloadType().getName())
                .header("x-egon-cola-event-id", eventId)
                .header("x-egon-cola-tenant-id", EgonColaTenantIdProvider.currentTenantId().toString());
        String traceId = MDC.get("traceId");
        if (traceId != null && !traceId.isBlank() && traceId.length() <= 128) {
            message.traceId(traceId).header("x-egon-cola-trace-id", traceId);
        }
        transactionalOutbox.enqueue(message.build());
    }
}
