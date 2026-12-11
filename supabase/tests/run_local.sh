#!/usr/bin/env bash
# Applies the migration to a throwaway Postgres 17 container and runs the RLS / XP tests.
set -euo pipefail
cd "$(dirname "$0")/.."
name=wakt-sql-test-$$
docker run -d --rm --name "$name" -e POSTGRES_PASSWORD=pw postgres:17-alpine >/dev/null
trap 'docker stop "$name" >/dev/null' EXIT
until docker exec "$name" pg_isready -U postgres >/dev/null 2>&1; do sleep 0.5; done
sleep 1
run() { docker exec -i "$name" psql -q -v ON_ERROR_STOP=1 -U postgres "$@"; }
run < tests/supabase_stub.sql
run < migrations/20261211000000_init.sql
run < tests/rls_test.sql
