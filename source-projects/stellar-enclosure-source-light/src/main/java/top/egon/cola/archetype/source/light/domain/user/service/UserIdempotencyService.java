package top.egon.cola.archetype.source.light.domain.user.service;

/** Request-claim capability owned by the user domain. */
public interface UserIdempotencyService {
    boolean claim(String key);
}
