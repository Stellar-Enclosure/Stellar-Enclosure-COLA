package top.egon.cola.archetype.source.web.domain.service;

import top.egon.cola.archetype.source.web.domain.events.OrganizationDomainEvent;

/** Domain-facing publication port for organization events; the transport sits behind Infrastructure. */
public interface OrganizationEventService {

    void publish(OrganizationDomainEvent event);
}
