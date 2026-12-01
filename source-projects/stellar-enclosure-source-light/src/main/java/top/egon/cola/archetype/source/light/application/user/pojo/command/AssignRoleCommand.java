package top.egon.cola.archetype.source.light.application.user.pojo.command;

public record AssignRoleCommand(
        Long userId,
        String roleCode,
        String operatorId,
        String idempotencyKey) {
    public AssignRoleCommand {
        requirePositive(userId, "userId");
    }

    private static void requirePositive(Long value, String field) {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException(field + " must be positive");
        }
    }
}
