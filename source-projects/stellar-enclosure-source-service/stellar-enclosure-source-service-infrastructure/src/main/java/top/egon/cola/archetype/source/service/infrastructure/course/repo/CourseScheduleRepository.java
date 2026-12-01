package top.egon.cola.archetype.source.service.infrastructure.course.repo;

import top.egon.cola.archetype.source.service.infrastructure.course.dao.CourseScheduleDAO;
import top.egon.cola.archetype.source.service.infrastructure.course.po.CourseSchedulePO;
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
@Repository("courseScheduleRepository")
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class CourseScheduleRepository extends EgonColaRepository<CourseScheduleDAO, CourseSchedulePO> {
    @Getter
    @Qualifier("courseScheduleDAO")
    private final CourseScheduleDAO baseMapper;
    @Getter(AccessLevel.PROTECTED)
    private final EgonColaMybatisPlusProperties properties;

    public List<CourseSchedulePO> selectOverlapping(Long courseId, Long classId, Instant startsAt, Instant endsAt) {
        return getBaseMapper().selectOverlapping(courseId, classId, startsAt, endsAt);
    }
}
