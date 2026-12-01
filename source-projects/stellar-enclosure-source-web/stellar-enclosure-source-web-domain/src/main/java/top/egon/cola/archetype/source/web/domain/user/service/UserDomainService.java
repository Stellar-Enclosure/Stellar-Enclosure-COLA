package top.egon.cola.archetype.source.web.domain.user.service;

import top.egon.cola.archetype.source.web.domain.user.entities.Role;
import top.egon.cola.archetype.source.web.domain.user.entities.User;
import top.egon.cola.archetype.source.web.domain.user.vos.RoleCode;
import top.egon.cola.archetype.source.web.domain.user.vos.UserId;

import java.util.Optional;

public interface UserDomainService {
    User create(UserId userId, String name, String email);

    User save(User user);

    Optional<User> findById(UserId userId);

    boolean existsByEmail(String normalizedEmail);

    Optional<Role> findRoleByCode(RoleCode code);

    Role saveRole(Role role);
}
