package top.egon.cola.archetype.source.web.infrastructure.mq.impl;

import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import top.egon.cola.archetype.source.web.infrastructure.mq.MqMessageService;
import top.egon.cola.archetype.source.web.infrastructure.mq.MqRouteEnum;
import top.egon.cola.archetype.source.web.infrastructure.mq.OrganizationEventMessage;
import top.egon.cola.component.common.mybatis.business.EgonColaTenantIdProvider;
import top.egon.cola.component.outbox.api.OutboxMessage;
import top.egon.cola.component.outbox.api.TransactionalOutbox;

/** Persists the event on the command's business transaction for RabbitMQ delivery. */
@Component("mqMessageService")
@ConditionalOnProperty(prefix = "organization.integrations.rabbit", name = "enabled", havingValue = "true")
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class RabbitMqMessageServiceImpl implements MqMessageService {
    private static final int MAX_OUTBOX_TRACE_ID_LENGTH = 128;

    private final TransactionalOutbox transactionalOutbox;

    @Override
    public void publish(MqRouteEnum route, Object payload) {
        if (!route.accepts(payload)) {
            throw new IllegalArgumentException("MQ_ROUTE_REJECTED: " + route.name());
        }
        OrganizationEventMessage event = (OrganizationEventMessage) payload;
        var message = OutboxMessage.builder()
                .channel("rabbitmq")
                .destination(route.getEventType())
                .schemaVersion(route.getSchemaVersion())
                .payload(event)
                .header(OrganizationEventMessage.EVENT_ID_HEADER, event.eventId())
                .header("x-egon-cola-tenant-id", EgonColaTenantIdProvider.currentTenantId().toString());
        String traceId = MDC.get("traceId");
        if (StringUtils.hasText(traceId) && traceId.length() <= MAX_OUTBOX_TRACE_ID_LENGTH) {
            message.traceId(traceId).header("x-egon-cola-trace-id", traceId);
        }
        transactionalOutbox.enqueue(message.build());
    }
}
