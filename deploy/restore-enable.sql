-- Put the closed-day guards back once the rows are in.
DO $$
DECLARE
    r record;
BEGIN
    FOR r IN
        SELECT n.nspname AS schema_name, c.relname AS table_name, t.tgname
          FROM pg_trigger t
          JOIN pg_class c ON c.oid = t.tgrelid
          JOIN pg_namespace n ON n.oid = c.relnamespace
         WHERE NOT t.tgisinternal
           AND (starts_with(t.tgname, 'trg_zz_') OR t.tgname = 'trg_shops_counter')
    LOOP
        EXECUTE format('ALTER TABLE %I.%I ENABLE TRIGGER %I', r.schema_name, r.table_name, r.tgname);
    END LOOP;
END $$;
