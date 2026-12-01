package top.egon.cola.archetype.source.web.domain.user.service;

import top.egon.cola.archetype.source.web.domain.user.aggregates.RolePermissionAggregate;
import top.egon.cola.archetype.source.web.domain.user.entities.Permission;
import top.egon.cola.archetype.source.web.domain.user.vos.PermissionCode;
import top.egon.cola.archetype.source.web.domain.user.vos.UserId;

import java.util.List;
import java.util.Optional;

public interface PermissionDomainService {
    void grant(RolePermissionAggregate aggregate, Permission permission);

    Optional<Permission> findByCode(PermissionCode code);

    List<Permission> findByUserId(UserId userId);

    Permission save(Permission permission);
}
