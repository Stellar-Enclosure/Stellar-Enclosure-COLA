package top.egon.cola.archetype.source.light.application.user.pojo.command;

public record GrantPermissionCommand(
        String roleCode,
        String permissionCode,
        String operatorId,
        String idempotencyKey) {
    public GrantPermissionCommand {
        if (roleCode == null || roleCode.isBlank()) {
            throw new IllegalArgumentException("roleCode must not be blank");
        }
    }
}
