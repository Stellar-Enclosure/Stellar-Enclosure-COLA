package top.egon.cola.archetype.source.light.domain.teaching.vos;

import java.time.Instant;
import java.util.UUID;

public record TeachingEvent(String type, Long aggregateId, Instant occurredAt, UUID eventId, String schemaVersion) {
    public static final String SCHEMA_VERSION = "v1";

    public static TeachingEvent classCreated(Long schoolClassId) {
        return new TeachingEvent("class.created", schoolClassId, Instant.now(), UUID.randomUUID(), SCHEMA_VERSION);
    }

    public static TeachingEvent courseCreated(Long courseId) {
        return new TeachingEvent("course.created", courseId, Instant.now(), UUID.randomUUID(), SCHEMA_VERSION);
    }

    public static TeachingEvent courseScheduled(Long schoolClassId) {
        return new TeachingEvent("schedule.created", schoolClassId, Instant.now(), UUID.randomUUID(), SCHEMA_VERSION);
    }
}
