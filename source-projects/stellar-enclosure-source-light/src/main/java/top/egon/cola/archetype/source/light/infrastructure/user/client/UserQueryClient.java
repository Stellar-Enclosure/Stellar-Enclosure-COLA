package top.egon.cola.archetype.source.light.infrastructure.user.client;

import top.egon.cola.archetype.source.light.domain.user.vos.ExternalUser;

import java.util.Optional;

/** Transport-facing user query client; profiles bind a local or HTTP implementation. */
public interface UserQueryClient {
    Optional<ExternalUser> findExternalUser(String externalId);
}
