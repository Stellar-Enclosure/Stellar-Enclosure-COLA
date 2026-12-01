package top.egon.cola.archetype.source.service.infrastructure.exam.repo;

import top.egon.cola.archetype.source.service.infrastructure.exam.dao.ExamDAO;
import top.egon.cola.archetype.source.service.infrastructure.exam.po.ExamPO;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;
import top.egon.cola.component.common.mybatis.autoconfigure.EgonColaMybatisPlusProperties;
import top.egon.cola.component.common.mybatis.extension.EgonColaRepository;
import java.util.Collection;
import java.util.List;
import java.time.Instant;

/** Logical persistence boundary; query implementations remain explicit Mapper SQL. */
@Slf4j
@Repository("examRepository")
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class ExamRepository extends EgonColaRepository<ExamDAO, ExamPO> {
    @Getter
    @Qualifier("examDAO")
    private final ExamDAO baseMapper;
    @Getter(AccessLevel.PROTECTED)
    private final EgonColaMybatisPlusProperties properties;

}
