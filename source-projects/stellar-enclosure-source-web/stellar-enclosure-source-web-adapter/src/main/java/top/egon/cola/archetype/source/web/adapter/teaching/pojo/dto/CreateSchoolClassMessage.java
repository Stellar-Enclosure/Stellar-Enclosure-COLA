package top.egon.cola.archetype.source.web.adapter.teaching.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import top.egon.cola.component.common.core.pojo.BasePojo;

public record CreateSchoolClassMessage(
        @NotBlank String requestId,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 120) String gradeCode) implements BasePojo {
    public CreateSchoolClassMessage {
        name = name == null ? null : name.trim();
        gradeCode = gradeCode == null ? null : gradeCode.trim();
    }
}
