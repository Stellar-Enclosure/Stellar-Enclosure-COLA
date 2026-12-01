package top.egon.cola.archetype.source.light.application.user.executor.event;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import top.egon.cola.archetype.source.light.application.user.executor.command.CreateUserCmdExe;
import top.egon.cola.archetype.source.light.application.user.pojo.convertor.UserApplicationConvertor;
import top.egon.cola.archetype.source.light.application.user.pojo.event.UserImportedEvent;

@Service("userImportedEventExe")
@Lazy
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class UserImportedEventExe {

    private final CreateUserCmdExe createUser;

    @Qualifier("userApplicationConvertorImpl")
    private final UserApplicationConvertor convertor;

    public void execute(UserImportedEvent event) {
        createUser.execute(convertor.toImportedCommand(event));
    }
}
