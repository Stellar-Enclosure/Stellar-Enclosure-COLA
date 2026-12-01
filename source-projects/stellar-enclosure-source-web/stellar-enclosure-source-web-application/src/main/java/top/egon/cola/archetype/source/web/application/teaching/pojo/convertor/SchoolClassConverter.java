package top.egon.cola.archetype.source.web.application.teaching.pojo.convertor;

import org.mapstruct.AnnotateWith;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.springframework.stereotype.Component;
import top.egon.cola.archetype.source.web.application.teaching.pojo.result.SchoolClassDetailResult;
import top.egon.cola.archetype.source.web.domain.teaching.entities.SchoolClass;
import top.egon.cola.archetype.source.web.domain.user.vos.UserId;
import top.egon.cola.component.common.core.converter.BaseForwardConverter;

/** School class entity-to-result projection; member identifiers flatten to their numeric values. */
@Mapper(componentModel = "spring", imports = UserId.class, unmappedTargetPolicy = ReportingPolicy.ERROR)
@AnnotateWith(value = Component.class, elements = @AnnotateWith.Element(strings = "schoolClassConverterImpl"))
public interface SchoolClassConverter extends BaseForwardConverter<SchoolClass, SchoolClassDetailResult> {

    @Override
    @Mapping(target = "id", expression = "java(source.id().value())")
    @Mapping(target = "name", source = "name")
    @Mapping(target = "gradeCode", expression = "java(source.gradeCode().value())")
    @Mapping(target = "gradeName", source = "gradeName")
    @Mapping(target = "status", expression = "java(source.status().getExternalCode())")
    @Mapping(target = "userIds", expression = "java(source.userIds().stream().map(UserId::value).toList())")
    SchoolClassDetailResult toTarget(SchoolClass source);

    /** Callable contract kept from the previous hand-written projection. */
    default SchoolClassDetailResult toResult(SchoolClass source) {
        return toTarget(source);
    }
}
