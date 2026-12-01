-- Add tenant-scoped business keys for both active and soft-deleted rows.
-- The existing partial indexes still enforce active-row uniqueness while deleted_at is NULL.
DO $egon$
BEGIN
    IF current_setting('egon_migration.role') = 'MASTER_DATA' THEN
        ALTER TABLE evaluation_course
            ADD CONSTRAINT uk_evaluation_course_tenant_code_deleted
            UNIQUE (tenant_id, code, deleted_at);
    ELSIF current_setting('egon_migration.role') = 'SHARD' THEN
        ALTER TABLE evaluation_exam_paper_t0
            ADD CONSTRAINT uk_evaluation_exam_paper_t0_tenant_exam_deleted
            UNIQUE (tenant_id, exam_id, deleted_at);
        ALTER TABLE evaluation_exam_paper_t1
            ADD CONSTRAINT uk_evaluation_exam_paper_t1_tenant_exam_deleted
            UNIQUE (tenant_id, exam_id, deleted_at);
        ALTER TABLE evaluation_score_t0
            ADD CONSTRAINT uk_evaluation_score_t0_tenant_exam_student_deleted
            UNIQUE (tenant_id, exam_id, student_id, deleted_at);
        ALTER TABLE evaluation_score_t1
            ADD CONSTRAINT uk_evaluation_score_t1_tenant_exam_student_deleted
            UNIQUE (tenant_id, exam_id, student_id, deleted_at);
    ELSE
        RAISE EXCEPTION 'Unknown managed DDL role';
    END IF;
END
$egon$;
