#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
api_schema="${1:-${PICKAROO_API_SCHEMA:-$repo_root/../PickarooAPI/schema/api.graphql}}"
android_schema="$repo_root/app/src/main/graphql/schema.graphqls"

if [[ ! -f "$api_schema" ]]; then
  echo "PickarooAPI schema not found: $api_schema" >&2
  echo "Pass its path as the first argument or set PICKAROO_API_SCHEMA." >&2
  exit 2
fi

if ! cmp -s "$api_schema" "$android_schema"; then
  echo "Android's Apollo schema is out of sync with PickarooAPI." >&2
  diff -u "$api_schema" "$android_schema" || true
  exit 1
fi

echo "Android Apollo schema matches PickarooAPI."
