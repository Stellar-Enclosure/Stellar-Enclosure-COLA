package top.egon.cola.archetype.source.light.domain.user.vos;

import java.time.Instant;
import java.util.UUID;

public record UserEvent(String type, Long aggregateId, Instant occurredAt, UUID eventId, String schemaVersion) {
    public static final String SCHEMA_VERSION = "v1";

    public static UserEvent created(Long userId) {
        return new UserEvent("user.created", userId, Instant.now(), UUID.randomUUID(), SCHEMA_VERSION);
    }

    public static UserEvent roleAssigned(Long userId) {
        return new UserEvent("user.role-assigned", userId, Instant.now(), UUID.randomUUID(), SCHEMA_VERSION);
    }

    public static UserEvent permissionGranted(Long roleId) {
        return new UserEvent("authorization.permission-granted", roleId, Instant.now(), UUID.randomUUID(), SCHEMA_VERSION);
    }

    public static UserEvent permissionGranted() {
        return new UserEvent("authorization.permission-granted", null, Instant.now(), UUID.randomUUID(), SCHEMA_VERSION);
    }
}
