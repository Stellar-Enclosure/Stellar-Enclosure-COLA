package top.egon.cola.archetype.source.light.infrastructure.aop;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Aspect
@Component("infrastructureLogAspect")
@Slf4j
public class InfrastructureLogAspect {

    // Apply MQ logging only to the Outbox implementation in infrastructure.mq.impl.
    @Around("execution(* top.egon.cola.archetype.source.light.infrastructure..client.impl..*.*(..))"
            + " || (execution(* *(..)) && within(top.egon.cola.archetype.source.light.infrastructure.mq.impl..*))")
    public Object logFailure(ProceedingJoinPoint joinPoint) throws Throwable {
        try {
            return joinPoint.proceed();
        } catch (RuntimeException exception) {
            log.error("Infrastructure call failed: {}", joinPoint.getSignature().toShortString(), exception);
            throw exception;
        }
    }
}
