package top.egon.cola.archetype.source.web.infrastructure.mq;

import io.micrometer.core.instrument.Metrics;
import lombok.extern.slf4j.Slf4j;
import top.egon.cola.component.outbox.delivery.DeliveryContext;
import top.egon.cola.component.outbox.delivery.DeliveryResult;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitDeliveryHandler;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitDestinationResolver;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitMessagePublisher;

/** Adds the Organization failure metric and log to the component's confirmed delivery. */
@Slf4j
public class OrganizationRabbitDeliveryHandler extends RabbitDeliveryHandler {
    public OrganizationRabbitDeliveryHandler(RabbitDestinationResolver destinations, RabbitMessagePublisher publisher) {
        super(destinations, publisher);
    }

    @Override
    public DeliveryResult deliver(DeliveryContext context) throws Exception {
        DeliveryResult result;
        try {
            result = super.deliver(context);
        } catch (Exception failure) {
            recordFailure(context, failure.getClass().getSimpleName(), failure, false);
            throw failure;
        }
        if (result.kind() != DeliveryResult.Kind.SUCCESS) {
            recordFailure(context, result.code(), null, result.kind() == DeliveryResult.Kind.PERMANENT_FAILURE);
        }
        return result;
    }

    private static void recordFailure(DeliveryContext context, String code, Exception failure, boolean permanent) {
        if (permanent || context.attempt() >= context.maxAttempts()) {
            Metrics.counter("organization.event.publish.failures", "eventType", context.destination()).increment();
        }
        log.atError().setCause(failure)
                .addKeyValue("eventId", context.headers().get(OrganizationEventMessage.EVENT_ID_HEADER))
                .addKeyValue("eventType", context.destination())
                .addKeyValue("messageId", context.messageId())
                .addKeyValue("attempt", context.attempt())
                .addKeyValue("failureCode", code)
                .log("Organization event delivery failed");
    }
}
