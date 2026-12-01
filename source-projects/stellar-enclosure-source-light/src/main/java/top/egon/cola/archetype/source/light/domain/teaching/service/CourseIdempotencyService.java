package top.egon.cola.archetype.source.light.domain.teaching.service;

/** Request-claim capability owned by the teaching domain. */
public interface CourseIdempotencyService {
    boolean claim(String key);
}
