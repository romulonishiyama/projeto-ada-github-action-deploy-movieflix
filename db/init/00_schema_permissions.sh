#!/bin/sh
set -e

psql -v ON_ERROR_STOP=1 \
  -v db_user="$POSTGRES_USER" \
  -v db_name="$POSTGRES_DB" \
  --username "$POSTGRES_USER" \
  --dbname "$POSTGRES_DB" <<-'EOSQL'
GRANT ALL ON SCHEMA public TO :"db_user";
ALTER ROLE :"db_user" IN DATABASE :"db_name" SET search_path TO public;
EOSQL
