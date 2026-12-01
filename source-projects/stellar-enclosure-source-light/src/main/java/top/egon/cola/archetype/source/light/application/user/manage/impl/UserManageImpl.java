package top.egon.cola.archetype.source.light.application.user.manage.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import top.egon.cola.archetype.source.light.application.user.manage.UserManage;
import top.egon.cola.archetype.source.light.application.user.pojo.command.CreateUserCommand;
import top.egon.cola.archetype.source.light.application.user.pojo.query.GetUserQuery;
import top.egon.cola.archetype.source.light.application.user.pojo.result.UserResult;
import top.egon.cola.archetype.source.light.application.user.executor.command.CreateUserCmdExe;
import top.egon.cola.archetype.source.light.application.user.executor.query.GetUserQueryExe;

@Service("userManageImpl")
@Lazy
@Slf4j
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class UserManageImpl implements UserManage {
    @Qualifier("createUserCmdExe")
    private final CreateUserCmdExe createUserCmdExe;

    @Qualifier("getUserQueryExe")
    private final GetUserQueryExe getUserQueryExe;

    @Override
    public UserResult create(CreateUserCommand command) {
        return createUserCmdExe.execute(command);
    }

    @Override
    public UserResult get(GetUserQuery query) {
        return getUserQueryExe.execute(query);
    }

}
