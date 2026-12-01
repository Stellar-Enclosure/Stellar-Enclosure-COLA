package top.egon.cola.archetype.source.service.application.course.manage;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import top.egon.cola.archetype.source.service.application.course.pojo.command.CreateCourseCommand;
import top.egon.cola.archetype.source.service.application.course.pojo.command.ScheduleCourseCommand;
import top.egon.cola.archetype.source.service.application.course.pojo.query.GetCourseQuery;
import top.egon.cola.archetype.source.service.application.course.pojo.query.PageCourseQuery;
import top.egon.cola.archetype.source.service.application.course.pojo.result.CourseResult;
import top.egon.cola.archetype.source.service.application.course.pojo.result.CourseScheduleResult;
import top.egon.cola.archetype.source.service.application.pojo.result.PageResult;

public interface CourseManage {

    CourseResult create(CreateCourseCommand command);

    CourseScheduleResult schedule(@NotNull @Valid ScheduleCourseCommand command);

    CourseResult get(@NotNull @Valid GetCourseQuery query);

    PageResult<CourseResult> page(@NotNull @Valid PageCourseQuery query);
}
