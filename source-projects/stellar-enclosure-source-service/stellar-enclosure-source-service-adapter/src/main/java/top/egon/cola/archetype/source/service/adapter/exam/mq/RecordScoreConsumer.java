package top.egon.cola.archetype.source.service.adapter.exam.mq;

import jakarta.validation.ConstraintViolationException;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.messaging.handler.annotation.Payload;
import top.egon.cola.archetype.source.service.adapter.exam.pojo.dto.RecordScoreMessage;
import top.egon.cola.archetype.source.service.common.enums.EvaluationDomainErrorCode;
import top.egon.cola.archetype.source.service.common.exception.EvaluationDomainException;
import top.egon.cola.archetype.source.service.application.exam.pojo.command.RecordScoreCommand;
import top.egon.cola.archetype.source.service.application.exam.manage.ScoreManage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component("recordScoreConsumer")
@ConditionalOnProperty(prefix = "app.integrations.rabbitmq", name = "enabled", havingValue = "true")
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class RecordScoreConsumer {
    @Qualifier("scoreManage")
    private final ScoreManage scoreManage;

    @RabbitListener(
            queues = "${app.integrations.rabbitmq.score-command-queue}",
            autoStartup = "${app.integrations.rabbitmq.listener-auto-startup:false}")
    public void consume(@Payload RecordScoreMessage message) {
        if (message.messageId() == null || message.messageId().isBlank() || message.occurredAt() == null
                || message.points() == null) {
            throw new AmqpRejectAndDontRequeueException("score command requires messageId, occurredAt and points");
        }
        try {
            scoreManage.recordFromMessage(new RecordScoreCommand(message.examId(), message.studentId(), message.points()));
        } catch (ConstraintViolationException invalidCommand) {
            throw new AmqpRejectAndDontRequeueException("invalid score command", invalidCommand);
        } catch (EvaluationDomainException rejection) {
            if (rejection.error() == EvaluationDomainErrorCode.SCORE_DUPLICATED
                    || rejection.error() == EvaluationDomainErrorCode.SCORE_OUT_OF_RANGE) {
                throw new AmqpRejectAndDontRequeueException(rejection.getMessage(), rejection);
            }
            throw rejection;
        }
    }
}
