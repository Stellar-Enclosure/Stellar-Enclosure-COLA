package top.egon.cola.archetype.source.light.application.teaching.executor.event;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import top.egon.cola.archetype.source.light.application.teaching.executor.command.CreateCourseCmdExe;
import top.egon.cola.archetype.source.light.application.teaching.pojo.convertor.TeachingApplicationConvertor;
import top.egon.cola.archetype.source.light.application.teaching.pojo.event.CourseImportedEvent;

@Service("courseImportedEventExe")
@Lazy
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class CourseImportedEventExe {

    private final CreateCourseCmdExe createCourse;

    @Qualifier("teachingApplicationConvertorImpl")
    private final TeachingApplicationConvertor convertor;

    public void execute(CourseImportedEvent event) {
        createCourse.execute(convertor.toImportedCommand(event));
    }
}
