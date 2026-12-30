#!/bin/sh
# Runs the schema and tests on a throwaway local PostgreSQL 16.
set -e
here=$(cd "$(dirname "$0")" && pwd)
B=/usr/lib/postgresql/16/bin
D=$(mktemp -d)
$B/initdb -D "$D/data" -U postgres >/dev/null
$B/pg_ctl -D "$D/data" -o "-k $D -c listen_addresses=''" -l "$D/log" -w start >/dev/null
trap '$B/pg_ctl -D "$D/data" -w stop >/dev/null' EXIT
P="psql -h $D -U postgres -v ON_ERROR_STOP=1 -q -At -d postgres"
$P -f "$here/local_stub.sql"
$P -f "$here/../migrations/0001_schema.sql"
$P -f "$here/test.sql"
