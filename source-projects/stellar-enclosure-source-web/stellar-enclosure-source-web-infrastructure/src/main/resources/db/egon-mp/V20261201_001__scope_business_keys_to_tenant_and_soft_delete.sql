-- Preserve the existing partial indexes: PostgreSQL considers NULL values distinct in the joint keys.
DO $egon$
BEGIN
    IF current_setting('egon_migration.role') = 'MASTER_DATA' THEN
        ALTER TABLE users
            DROP CONSTRAINT users_email_key,
            ADD CONSTRAINT uk_users_tenant_email_deleted_at UNIQUE (tenant_id, email, deleted_at);
        ALTER TABLE roles
            DROP CONSTRAINT roles_code_key,
            ADD CONSTRAINT uk_roles_tenant_code_deleted_at UNIQUE (tenant_id, code, deleted_at);
        ALTER TABLE permissions
            DROP CONSTRAINT permissions_code_key,
            ADD CONSTRAINT uk_permissions_tenant_code_deleted_at UNIQUE (tenant_id, code, deleted_at);
        ALTER TABLE grades
            DROP CONSTRAINT grades_code_key,
            ADD CONSTRAINT uk_grades_tenant_code_deleted_at UNIQUE (tenant_id, code, deleted_at);
    END IF;
END
$egon$;
