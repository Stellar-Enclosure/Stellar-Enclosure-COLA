-- Keep the existing partial indexes for active rows (deleted_at IS NULL).
-- The lifecycle constraints below also cover non-null deletion timestamps.
DO $egon$
BEGIN
    IF current_setting('egon_migration.role') = 'MASTER_DATA' THEN
        ALTER TABLE courses
            ADD CONSTRAINT uk_courses_tenant_code_deleted UNIQUE (tenant_id, course_code, deleted_at),
            DROP CONSTRAINT uk_courses_code;
        ALTER TABLE roles
            ADD CONSTRAINT uk_roles_tenant_code_deleted UNIQUE (tenant_id, code, deleted_at);
        ALTER TABLE permissions
            ADD CONSTRAINT uk_permissions_tenant_code_deleted UNIQUE (tenant_id, code, deleted_at);
        ALTER TABLE user_roles
            ADD CONSTRAINT uk_user_roles_tenant_member_deleted UNIQUE (tenant_id, user_id, role_code, deleted_at);
        ALTER TABLE role_permissions
            ADD CONSTRAINT uk_role_permissions_tenant_grant_deleted UNIQUE (tenant_id, role_code, permission_code, deleted_at);
    ELSIF current_setting('egon_migration.role') = 'SHARD' THEN
        -- The preceding shard-alignment migration renamed the physical tables to t0 and t1.
        ALTER TABLE class_course_schedules_t0
            ADD CONSTRAINT uk_class_course_start_tenant_deleted_0
                UNIQUE (tenant_id, school_class_id, course_id, starts_at, deleted_at),
            DROP CONSTRAINT uk_class_course_start_0;
        ALTER TABLE class_course_schedules_t1
            ADD CONSTRAINT uk_class_course_start_tenant_deleted_1
                UNIQUE (tenant_id, school_class_id, course_id, starts_at, deleted_at),
            DROP CONSTRAINT uk_class_course_start_1;
    END IF;
END
$egon$;
