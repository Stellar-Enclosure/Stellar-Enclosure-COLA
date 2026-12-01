package top.egon.cola.archetype.source.service.application.exam.manage;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.RecordScoreCommand;
import top.egon.cola.archetype.source.service.application.exam.pojo.query.GetScoreQuery;
import top.egon.cola.archetype.source.service.application.exam.pojo.query.PageScoreQuery;
import top.egon.cola.archetype.source.service.application.exam.pojo.result.ScoreResult;
import top.egon.cola.archetype.source.service.application.pojo.result.PageResult;

public interface ScoreManage {
    ScoreResult record(@NotNull @Valid RecordScoreCommand command);

    /** Accepts replay of the same points for an already recorded score. */
    ScoreResult recordFromMessage(@NotNull @Valid RecordScoreCommand command);
    ScoreResult get(@NotNull @Valid GetScoreQuery query);
    PageResult<ScoreResult> page(@NotNull @Valid PageScoreQuery query);
}
