package top.egon.cola.archetype.source.web.infrastructure.mq;

import java.time.Instant;
import java.util.Map;

public record OrganizationEventMessage(
        String eventId, String eventType, Long aggregateId, Instant occurredAt, Map<String, String> payload) {
    public static final String EVENT_ID_HEADER = "x-egon-cola-event-id";

    public OrganizationEventMessage { payload = Map.copyOf(payload); }
}
