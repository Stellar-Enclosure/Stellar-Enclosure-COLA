package top.egon.cola.archetype.source.light.application.user.pojo.event;

import lombok.AllArgsConstructor;
import top.egon.cola.component.common.core.pojo.BasePojo;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@Builder
public class UserImportedEvent implements BasePojo {
    private String externalId;
    private String name;
    private String email;
    private String operatorId;
    private String requestId;
}
