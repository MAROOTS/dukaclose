#!/bin/sh
set -e

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres -v app_pw="$DUKA_DB_PASSWORD" <<'SQL'
CREATE ROLE duka_app LOGIN PASSWORD :'app_pw';
CREATE DATABASE duka_close OWNER duka_app ENCODING 'UTF8';
SQL

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname duka_close <<'SQL'
REVOKE ALL ON DATABASE duka_close FROM PUBLIC;
GRANT ALL ON DATABASE duka_close TO duka_app;
SQL