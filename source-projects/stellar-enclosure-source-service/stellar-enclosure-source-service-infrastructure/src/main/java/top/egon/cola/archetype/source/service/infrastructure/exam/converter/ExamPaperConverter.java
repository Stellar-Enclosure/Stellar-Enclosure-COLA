package top.egon.cola.archetype.source.service.infrastructure.exam.converter;

import top.egon.cola.archetype.source.service.domain.exam.entities.ExamPaper;
import top.egon.cola.archetype.source.service.domain.exam.enums.ExamPaperStatus;
import top.egon.cola.archetype.source.service.domain.exam.vos.ExamId;
import top.egon.cola.archetype.source.service.infrastructure.exam.po.ExamPaperPO;
import org.mapstruct.Mapper;
import org.mapstruct.BeanMapping;
import org.mapstruct.Named;
import org.mapstruct.ObjectFactory;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import top.egon.cola.component.common.core.converter.BaseConverter;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ExamPaperConverter extends BaseConverter<ExamPaper, ExamPaperPO> {

    @Override
    @Mapping(target = "tenantId", ignore = true)
    @Mapping(target = "createUserId", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateUserId", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "examId", expression = "java(source.getExamId().value())")
    @Mapping(target = "status", expression = "java(source.getStatus().getExternalCode())")
    ExamPaperPO toTarget(ExamPaper source);

    @Override
    @BeanMapping(ignoreByDefault = true, qualifiedByName = "restoreDomain")
    ExamPaper toSource(ExamPaperPO target);

    @ObjectFactory
    @Named("restoreDomain")
    default ExamPaper restoreDomain(ExamPaperPO target) {
        return new ExamPaper(
                target.getId(), new ExamId(target.getExamId()), target.getTitle(),
                target.getTotalPoints(), ExamPaperStatus.fromExternalCode(target.getStatus()), target.getVersion());
    }
}
