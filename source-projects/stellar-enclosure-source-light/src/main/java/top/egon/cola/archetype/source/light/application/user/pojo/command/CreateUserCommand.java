package top.egon.cola.archetype.source.light.application.user.pojo.command;

public record CreateUserCommand(
        String externalId,
        String name,
        String email,
        String operatorId,
        String idempotencyKey) {
}
