package top.egon.cola.archetype.source.light.application.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;
import top.egon.cola.archetype.source.light.application.teaching.executor.command.CreateCourseCmdExe;
import top.egon.cola.archetype.source.light.application.teaching.executor.command.CreateSchoolClassCmdExe;
import top.egon.cola.archetype.source.light.application.teaching.executor.command.ScheduleCourseCmdExe;
import top.egon.cola.archetype.source.light.application.teaching.manage.impl.CourseManageImpl;
import top.egon.cola.archetype.source.light.application.teaching.manage.impl.SchoolClassManageImpl;
import top.egon.cola.archetype.source.light.application.teaching.pojo.command.CreateSchoolClassCommand;
import top.egon.cola.archetype.source.light.application.teaching.pojo.command.ScheduleCourseCommand;
import top.egon.cola.archetype.source.light.application.user.executor.command.AssignRoleCmdExe;
import top.egon.cola.archetype.source.light.application.user.executor.command.CreateUserCmdExe;
import top.egon.cola.archetype.source.light.application.user.executor.command.GrantPermissionCmdExe;
import top.egon.cola.archetype.source.light.application.user.manage.impl.PermissionManageImpl;
import top.egon.cola.archetype.source.light.application.user.manage.impl.RoleManageImpl;
import top.egon.cola.archetype.source.light.application.user.manage.impl.UserManageImpl;
import top.egon.cola.archetype.source.light.application.user.pojo.command.AssignRoleCommand;
import top.egon.cola.archetype.source.light.application.user.pojo.command.GrantPermissionCommand;
import top.egon.cola.archetype.source.light.infrastructure.teaching.service.impl.CourseDomainServiceImpl;
import top.egon.cola.archetype.source.light.infrastructure.teaching.service.impl.SchoolClassDomainServiceImpl;
import top.egon.cola.archetype.source.light.infrastructure.user.service.impl.PermissionDomainServiceImpl;
import top.egon.cola.archetype.source.light.infrastructure.user.service.impl.RoleDomainServiceImpl;
import top.egon.cola.archetype.source.light.infrastructure.user.service.impl.UserDomainServiceImpl;

class LocalTransactionBoundaryTest {

    @Test
    void keeps_the_declarative_write_transactions_on_command_executors() throws NoSuchMethodException {
        assertTransactional(AssignRoleCmdExe.class, AssignRoleCommand.class);
        assertTransactional(GrantPermissionCmdExe.class, GrantPermissionCommand.class);
        assertTransactional(CreateSchoolClassCmdExe.class, CreateSchoolClassCommand.class);
        assertTransactional(ScheduleCourseCmdExe.class, ScheduleCourseCommand.class);
    }

    @Test
    void keeps_facades_domain_services_and_external_lookups_outside_declarative_transactions() {
        var types = List.of(UserManageImpl.class, RoleManageImpl.class, PermissionManageImpl.class,
                CourseManageImpl.class, SchoolClassManageImpl.class, UserDomainServiceImpl.class,
                RoleDomainServiceImpl.class, PermissionDomainServiceImpl.class, CourseDomainServiceImpl.class,
                SchoolClassDomainServiceImpl.class, CreateUserCmdExe.class, CreateCourseCmdExe.class);

        for (Class<?> type : types) {
            assertThat(type.isAnnotationPresent(Transactional.class)).as(type.getName()).isFalse();
            assertThat(Arrays.stream(type.getDeclaredMethods()))
                    .noneMatch(method -> method.isAnnotationPresent(Transactional.class));
        }
    }

    private static void assertTransactional(Class<?> executor, Class<?> command) throws NoSuchMethodException {
        assertThat(executor.getMethod("execute", command).isAnnotationPresent(Transactional.class)).isTrue();
    }
}
