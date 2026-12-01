package top.egon.cola.archetype.source.light.application.teaching.manage.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import top.egon.cola.archetype.source.light.application.teaching.manage.CourseManage;
import top.egon.cola.archetype.source.light.application.teaching.pojo.command.CreateCourseCommand;
import top.egon.cola.archetype.source.light.application.teaching.pojo.query.GetCourseQuery;
import top.egon.cola.archetype.source.light.application.teaching.pojo.result.CourseResult;
import top.egon.cola.archetype.source.light.application.teaching.executor.command.CreateCourseCmdExe;
import top.egon.cola.archetype.source.light.application.teaching.executor.query.GetCourseQueryExe;

@Service("courseManageImpl")
@Lazy
@Slf4j
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class CourseManageImpl implements CourseManage {
    @Qualifier("createCourseCmdExe")
    private final CreateCourseCmdExe createCourseCmdExe;

    @Qualifier("getCourseQueryExe")
    private final GetCourseQueryExe getCourseQueryExe;

    @Override
    public CourseResult create(CreateCourseCommand command) {
        return createCourseCmdExe.execute(command);
    }

    @Override
    public CourseResult get(GetCourseQuery query) {
        return getCourseQueryExe.execute(query);
    }

}
