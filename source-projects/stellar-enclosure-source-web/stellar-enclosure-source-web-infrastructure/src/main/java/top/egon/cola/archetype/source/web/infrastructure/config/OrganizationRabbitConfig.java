package top.egon.cola.archetype.source.web.infrastructure.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListenerConfigurer;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import top.egon.cola.archetype.source.web.infrastructure.mq.MqRouteEnum;
import top.egon.cola.archetype.source.web.infrastructure.mq.OrganizationEventMessage;
import top.egon.cola.archetype.source.web.infrastructure.mq.OrganizationRabbitDeliveryHandler;
import top.egon.cola.component.outbox.autoconfigure.TransactionalOutboxProperties;
import top.egon.cola.component.outbox.common.exception.OutboxValidationException;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitDeliveryTarget;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitDestinationResolver;
import top.egon.cola.component.outbox.delivery.rabbitmq.RabbitMessagePublisher;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Declares the topology straight from the closed route table, so exchange, queue and dead-letter
 * naming has one owner instead of a per-bean copy. The declared names stay exactly on the wire.
 */
@Configuration("organizationRabbitConfig")
@ConditionalOnProperty(prefix = "organization.integrations.rabbit", name = "enabled", havingValue = "true")
public class OrganizationRabbitConfig {

    @Bean
    RabbitListenerConfigurer organizationRabbitValidation(LocalValidatorFactoryBean validator) {
        return registrar -> registrar.setValidator(validator);
    }

    @Bean
    MessageConverter organizationRabbitMessageConverter() {
        return new JacksonJsonMessageConverter(OrganizationEventMessage.class.getPackageName());
    }

    @Bean
    public RabbitDestinationResolver organizationOutboxDestinations(TransactionalOutboxProperties properties) {
        var confirmTimeout = properties.getRabbitmq().getConfirmTimeout();
        var targets = Arrays.stream(MqRouteEnum.values())
                .filter(route -> route.getEventType() != null)
                .collect(Collectors.toUnmodifiableMap(MqRouteEnum::getEventType, route -> new RabbitDeliveryTarget(
                        route.getExchange(), route.getRoutingKey(), true, confirmTimeout,
                        Map.of("__TypeId__", OrganizationEventMessage.class.getName()))));
        return destination -> {
            RabbitDeliveryTarget target = targets.get(destination);
            if (target == null) {
                throw new OutboxValidationException("Unknown Organization event destination: " + destination);
            }
            return target;
        };
    }

    @Bean
    OrganizationRabbitDeliveryHandler organizationRabbitDeliveryHandler(
            RabbitDestinationResolver destinations, RabbitMessagePublisher publisher) {
        return new OrganizationRabbitDeliveryHandler(destinations, publisher);
    }

    @Bean public TopicExchange commandExchange() {
        return exchange(MqRouteEnum.COMMAND_EXCHANGE);
    }

    @Bean public TopicExchange eventExchange() {
        return exchange(MqRouteEnum.EVENT_EXCHANGE);
    }

    @Bean public TopicExchange deadLetterExchange() {
        return exchange(MqRouteEnum.DEAD_LETTER_EXCHANGE);
    }

    @Bean public Queue createUserQueue() {
        return commandQueue(MqRouteEnum.USER_CREATE_COMMAND);
    }

    @Bean public Queue createSchoolClassQueue() {
        return commandQueue(MqRouteEnum.SCHOOL_CLASS_CREATE_COMMAND);
    }

    @Bean public Queue createUserDeadLetterQueue() {
        return QueueBuilder.durable(MqRouteEnum.CREATE_USER_DEAD_LETTER_QUEUE).build();
    }

    @Bean public Queue createSchoolClassDeadLetterQueue() {
        return QueueBuilder.durable(MqRouteEnum.CREATE_SCHOOL_CLASS_DEAD_LETTER_QUEUE).build();
    }

    @Bean public Binding createUserBinding() {
        return BindingBuilder.bind(createUserQueue()).to(commandExchange())
                .with(MqRouteEnum.USER_CREATE_COMMAND.getRoutingKey());
    }

    @Bean public Binding createSchoolClassBinding() {
        return BindingBuilder.bind(createSchoolClassQueue()).to(commandExchange())
                .with(MqRouteEnum.SCHOOL_CLASS_CREATE_COMMAND.getRoutingKey());
    }

    @Bean public Binding createUserDeadLetterBinding() {
        return BindingBuilder.bind(createUserDeadLetterQueue()).to(deadLetterExchange())
                .with(MqRouteEnum.USER_CREATE_COMMAND.getDeadLetterRoutingKey());
    }

    @Bean public Binding createSchoolClassDeadLetterBinding() {
        return BindingBuilder.bind(createSchoolClassDeadLetterQueue()).to(deadLetterExchange())
                .with(MqRouteEnum.SCHOOL_CLASS_CREATE_COMMAND.getDeadLetterRoutingKey());
    }

    private static TopicExchange exchange(String name) {
        return new TopicExchange(name, MqRouteEnum.USER_CREATE_COMMAND.isDurable(), false);
    }

    private static Queue commandQueue(MqRouteEnum route) {
        return QueueBuilder.durable(route.getQueue())
                .deadLetterExchange(MqRouteEnum.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(route.getDeadLetterRoutingKey())
                .build();
    }
}
