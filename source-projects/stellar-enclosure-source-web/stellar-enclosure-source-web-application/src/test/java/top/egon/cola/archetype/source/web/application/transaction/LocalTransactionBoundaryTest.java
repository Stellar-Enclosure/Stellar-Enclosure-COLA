package top.egon.cola.archetype.source.web.application.transaction;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;
import top.egon.cola.archetype.source.web.application.teaching.executor.command.AssignUserToClassCmdExe;
import top.egon.cola.archetype.source.web.application.teaching.executor.command.CreateGradeCmdExe;
import top.egon.cola.archetype.source.web.application.teaching.executor.command.CreateSchoolClassCmdExe;
import top.egon.cola.archetype.source.web.application.teaching.manage.impl.GradeManageImpl;
import top.egon.cola.archetype.source.web.application.teaching.manage.impl.SchoolClassManageImpl;
import top.egon.cola.archetype.source.web.application.user.executor.command.AssignRoleCmdExe;
import top.egon.cola.archetype.source.web.application.user.executor.command.CreateUserCmdExe;
import top.egon.cola.archetype.source.web.application.user.executor.command.GrantPermissionCmdExe;
import top.egon.cola.archetype.source.web.application.user.manage.impl.PermissionManageImpl;
import top.egon.cola.archetype.source.web.application.user.manage.impl.RoleManageImpl;
import top.egon.cola.archetype.source.web.application.user.manage.impl.UserManageImpl;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class LocalTransactionBoundaryTest {

    @Test
    void commandExecutorsOwnTheTransaction() {
        for (Class<?> executor : List.of(CreateUserCmdExe.class, AssignRoleCmdExe.class,
                GrantPermissionCmdExe.class, CreateGradeCmdExe.class, CreateSchoolClassCmdExe.class,
                AssignUserToClassCmdExe.class)) {
            Method execute = Arrays.stream(executor.getDeclaredMethods()).filter(method -> method.getName().equals("execute"))
                    .findFirst().orElseThrow();
            assertNotNull(execute.getAnnotation(Transactional.class), executor.getSimpleName());
        }
        for (Class<?> manage : List.of(UserManageImpl.class, RoleManageImpl.class, PermissionManageImpl.class,
                GradeManageImpl.class, SchoolClassManageImpl.class)) {
            assertNull(manage.getAnnotation(Transactional.class), manage.getSimpleName());
            for (Method method : manage.getDeclaredMethods()) {
                assertNull(method.getAnnotation(Transactional.class), method.getName());
            }
        }
    }
}
