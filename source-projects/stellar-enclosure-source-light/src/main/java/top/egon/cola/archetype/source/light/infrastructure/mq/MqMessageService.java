package top.egon.cola.archetype.source.light.infrastructure.mq;

/** Single outbound boundary shared by the Outbox and the explicit local mode. */
public interface MqMessageService {
    void publish(MqRouteEnum route, Object payload, String eventId);
}
