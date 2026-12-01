package top.egon.cola.archetype.source.service.infrastructure.exam.repo;

import top.egon.cola.archetype.source.service.infrastructure.exam.dao.ScoreDAO;
import top.egon.cola.archetype.source.service.infrastructure.exam.po.ScorePO;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;
import top.egon.cola.component.common.mybatis.autoconfigure.EgonColaMybatisPlusProperties;
import top.egon.cola.component.common.mybatis.extension.EgonColaRepository;
import java.util.List;

/** Logical persistence boundary; query implementations remain explicit Mapper SQL. */
@Slf4j
@Repository("scoreRepository")
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class ScoreRepository extends EgonColaRepository<ScoreDAO, ScorePO> {
    @Getter
    @Qualifier("scoreDAO")
    private final ScoreDAO baseMapper;
    @Getter(AccessLevel.PROTECTED)
    private final EgonColaMybatisPlusProperties properties;

    public ScorePO selectByExamIdAndId(Long examId, Long id) {
        return getBaseMapper().selectByExamIdAndId(examId, id);
    }

    public ScorePO selectByExamIdAndStudentId(Long examId, Long studentId) {
        return getBaseMapper().selectByExamIdAndStudentId(examId, studentId);
    }

    public List<ScorePO> selectPageByExamId(Long examId, int limit, int offset) {
        return getBaseMapper().selectPageByExamId(examId, limit, offset);
    }

    public long countByExamId(Long examId) {
        return getBaseMapper().countByExamId(examId);
    }
}
