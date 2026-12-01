package top.egon.cola.archetype.source.light.application.teaching.pojo.event;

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
public class CourseImportedEvent implements BasePojo {
    private String code;
    private String name;
    private String operatorId;
    private String requestId;
}
