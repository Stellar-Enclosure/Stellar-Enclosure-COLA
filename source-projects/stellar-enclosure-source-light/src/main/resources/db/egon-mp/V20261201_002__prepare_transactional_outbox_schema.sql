-- Prepare the technical namespace on each managed primary.
-- The component's fixed db/egon-outbox-mp/manifest.json owns its tables, indexes and history.
DO $outbox$
BEGIN
    IF pg_catalog.to_regnamespace('egon_outbox') IS NULL THEN
        CREATE SCHEMA IF NOT EXISTS egon_outbox;
    END IF;
    IF pg_catalog.to_regclass('egon_outbox.egon_cola_outbox_message') IS NULL THEN
        RAISE EXCEPTION 'OUTBOX_COMPONENT_SCHEMA_REQUIRED';
    END IF;
END;
$outbox$;
