package top.egon.cola.archetype.source.service.adapter.exam.mq;

import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import top.egon.cola.archetype.source.service.adapter.exam.pojo.dto.RecordScoreMessage;
import top.egon.cola.archetype.source.service.application.exam.manage.ScoreManage;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.RecordScoreCommand;
import top.egon.cola.archetype.source.service.common.enums.EvaluationDomainErrorCode;
import top.egon.cola.archetype.source.service.common.exception.EvaluationDomainException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RecordScoreConsumerTest {

    private final ScoreManage scoreManage = mock(ScoreManage.class);
    private final RecordScoreConsumer consumer = new RecordScoreConsumer(scoreManage);
    private final RecordScoreMessage message = new RecordScoreMessage(
            "message-1", 4001L, 6001L, 92, Instant.EPOCH);
    private final RecordScoreCommand command = new RecordScoreCommand(4001L, 6001L, 92);

    @Test
    void delegatesValidDeliveryToTheScoreUseCase() {
        consumer.consume(message);

        verify(scoreManage).recordFromMessage(command);
    }

    @Test
    void rejectsInvalidEnvelopeAndPayloadWithoutRequeue() {
        assertThatThrownBy(() -> consumer.consume(new RecordScoreMessage("", 4001L, 6001L, 92, Instant.EPOCH)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> consumer.consume(new RecordScoreMessage("message-2", 4001L, 6001L, null, Instant.EPOCH)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(scoreManage);

        var invalid = new RecordScoreMessage("message-2", 4001L, 6001L, 101, Instant.EPOCH);
        when(scoreManage.recordFromMessage(new RecordScoreCommand(invalid.examId(), invalid.studentId(), invalid.points())))
                .thenThrow(new ConstraintViolationException(Set.of()));
        assertThatThrownBy(() -> consumer.consume(invalid))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void rejectsConflictsAndScoresOutOfPaperRangeWithoutRequeue() {
        var unavailable = new EvaluationDomainException(EvaluationDomainErrorCode.PORT_FAILURE, "port failed");
        when(scoreManage.recordFromMessage(command)).thenThrow(new EvaluationDomainException(
                EvaluationDomainErrorCode.SCORE_DUPLICATED, "already recorded"))
                .thenThrow(new EvaluationDomainException(
                        EvaluationDomainErrorCode.SCORE_OUT_OF_RANGE, "score is outside paper range"))
                .thenThrow(unavailable);

        assertThatThrownBy(() -> consumer.consume(message))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class).hasMessage("already recorded");
        assertThatThrownBy(() -> consumer.consume(message))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class).hasMessage("score is outside paper range");
        assertThatThrownBy(() -> consumer.consume(message)).isSameAs(unavailable);
    }
}
