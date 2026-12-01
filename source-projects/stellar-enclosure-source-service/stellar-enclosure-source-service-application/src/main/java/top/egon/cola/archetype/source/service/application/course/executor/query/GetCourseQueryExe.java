package top.egon.cola.archetype.source.service.application.course.executor.query;

import top.egon.cola.archetype.source.service.application.course.pojo.convertor.CourseApplicationConverter;
import top.egon.cola.archetype.source.service.application.course.pojo.query.GetCourseQuery;
import top.egon.cola.archetype.source.service.application.course.pojo.result.CourseResult;
import top.egon.cola.archetype.source.service.common.enums.ApplicationErrorCode;
import top.egon.cola.archetype.source.service.common.exception.ApplicationException;
import top.egon.cola.archetype.source.service.domain.course.service.CourseDomainService;
import top.egon.cola.archetype.source.service.domain.course.vos.CourseId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service("getCourseQueryExe")
@Slf4j
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class GetCourseQueryExe {

    @Qualifier("courseDomainService")
    private final CourseDomainService courseDomainService;

    @Qualifier("courseApplicationConverterImpl")
    private final CourseApplicationConverter converter;

    public CourseResult execute(GetCourseQuery query) {
        return courseDomainService.findById(new CourseId(query.courseId()))
                .map(converter::toResult)
                .orElseThrow(() -> new ApplicationException(
                        ApplicationErrorCode.COURSE_NOT_FOUND, "course not found"));
    }
}
