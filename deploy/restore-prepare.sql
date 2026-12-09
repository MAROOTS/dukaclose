-- Data from a closed day is historical, but the live database refuses to insert it.
-- Turn those guards off only while a dump is being loaded back. The rules that
-- check the totals stay on, and they run when the load commits.
DO $$
DECLARE
    n_zz int;
    r    record;
BEGIN
    SELECT count(*) INTO n_zz
      FROM pg_trigger
     WHERE NOT tgisinternal AND starts_with(tgname, 'trg_zz_');
    IF n_zz < 9 OR NOT EXISTS (
        SELECT 1 FROM pg_trigger WHERE NOT tgisinternal AND tgname = 'trg_shops_counter') THEN
        RAISE EXCEPTION 'Refusing to load data: the closed-day triggers are not all here';
    END IF;

    FOR r IN
        SELECT n.nspname AS schema_name, c.relname AS table_name, t.tgname
          FROM pg_trigger t
          JOIN pg_class c ON c.oid = t.tgrelid
          JOIN pg_namespace n ON n.oid = c.relnamespace
         WHERE NOT t.tgisinternal
           AND (starts_with(t.tgname, 'trg_zz_') OR t.tgname = 'trg_shops_counter')
    LOOP
        EXECUTE format('ALTER TABLE %I.%I DISABLE TRIGGER %I', r.schema_name, r.table_name, r.tgname);
    END LOOP;
END $$;
