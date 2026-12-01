package top.egon.cola.archetype.source.service.infrastructure.course.repo;

import top.egon.cola.archetype.source.service.infrastructure.course.dao.CourseDAO;
import top.egon.cola.archetype.source.service.infrastructure.course.po.CoursePO;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import top.egon.cola.component.common.mybatis.autoconfigure.EgonColaMybatisPlusProperties;
import top.egon.cola.component.common.mybatis.extension.EgonColaRepository;
import top.egon.cola.component.common.mybatis.business.EgonColaTenantIdProvider;
import top.egon.cola.component.common.cache.consistency.EgonColaCacheMutationExecutor;
import java.util.List;

/** Logical persistence boundary; query implementations remain explicit Mapper SQL. */
@Slf4j
@Repository("courseRepository")
@RequiredArgsConstructor(onConstructor_ = @Autowired)
@CacheConfig(cacheNames = "CoursePO")
public class CourseRepository extends EgonColaRepository<CourseDAO, CoursePO> {
    @Getter
    @Qualifier("courseDAO")
    private final CourseDAO baseMapper;
    @Getter(AccessLevel.PROTECTED)
    private final EgonColaMybatisPlusProperties properties;

    @Qualifier("egonColaCacheMutationExecutor")
    private final ObjectProvider<EgonColaCacheMutationExecutor> cacheMutations;

    public CoursePO selectByCode(String code) {
        return getBaseMapper().selectByCode(code);
    }

    public com.baomidou.mybatisplus.core.metadata.IPage<CoursePO> selectActivePage(com.baomidou.mybatisplus.core.metadata.IPage<CoursePO> page) {
        return getBaseMapper().selectActivePage(page);
    }

    /**
     * 通过 Spring 代理调用；sync 模式缓存短 TTL 空值，不与 unless 混用。
     */
    @Cacheable(keyGenerator = "egonColaRepositoryKeyGenerator", sync = true)
    public CoursePO findCachedById(Long id) {
        return getById(id);
    }

    /**
     * 缓存写入口必须与读入口使用相同区域和 Key；普通 CRUD 不再隐式失效缓存。
     */
    @CacheEvict(keyGenerator = "egonColaRepositoryKeyGenerator", condition = "#result && !#root.target.componentCacheMutationEnabled()")
    public boolean updateCachedById(CoursePO entity) {
        return mutateCache(entity, () -> updateById(entity));
    }

    @CacheEvict(keyGenerator = "egonColaRepositoryKeyGenerator", condition = "#result && !#root.target.componentCacheMutationEnabled()")
    public boolean saveCached(CoursePO entity) {
        return mutateCache(entity, () -> save(entity));
    }

    @CacheEvict(keyGenerator = "egonColaRepositoryKeyGenerator", condition = "#result && !#root.target.componentCacheMutationEnabled()")
    public boolean removeCachedById(CoursePO entity) {
        return mutateCache(entity, () -> removeById(entity));
    }

    public boolean componentCacheMutationEnabled() {
        return cacheMutations.getIfAvailable() != null;
    }

    private boolean mutateCache(CoursePO entity, java.util.function.Supplier<Boolean> write) {
        long tenant = EgonColaTenantIdProvider.currentTenantId();
        if (entity == null || entity.getId() == null || entity.getId() <= 0
                || (entity.getTenantId() != null && entity.getTenantId() != tenant)) {
            throw new IllegalArgumentException("CACHE_KEY_TENANT_MISMATCH");
        }
        EgonColaCacheMutationExecutor executor = cacheMutations.getIfAvailable();
        return executor == null ? write.get() : executor.execute("CoursePO", List.of(tenant + ":" + entity.getId()), write);
    }
}
