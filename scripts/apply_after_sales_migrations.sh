#!/usr/bin/env bash
set -Eeuo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

COMPOSE=(docker compose -f compose.production.yaml)

for required_file in compose.production.yaml .env; do
  if [[ ! -f "$required_file" ]]; then
    echo "Missing $required_file. Run this script from the production repository with its existing .env file." >&2
    exit 1
  fi
done

for migration in \
  sql/upgrade_commerce_operations.sql \
  sql/upgrade_after_sales_warranty.sql \
  sql/upgrade_returns_inventory_finance.sql \
  sql/upgrade_after_sales_separate_flows.sql; do
  if [[ ! -f "$migration" ]]; then
    echo "Missing migration: $migration" >&2
    exit 1
  fi
done

"${COMPOSE[@]}" config --quiet
if ! "${COMPOSE[@]}" exec -T db sh -lc 'mysqladmin ping -h 127.0.0.1 -uroot -p"$MYSQL_ROOT_PASSWORD" --silent' >/dev/null; then
  echo "The production MySQL container is not ready. Start the production stack first." >&2
  exit 1
fi

umask 077
mkdir -p backups
BACKUP="backups/nextech_before_after_sales_$(date +%Y%m%d_%H%M%S).sql.gz"
echo "Creating protected database backup: $BACKUP"
if ! "${COMPOSE[@]}" exec -T db sh -lc \
  'exec mysqldump --single-transaction --routines --triggers --events --no-tablespaces -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"' \
  | gzip > "$BACKUP"; then
  rm -f "$BACKUP"
  echo "Database backup failed. No migration was applied." >&2
  exit 1
fi
if [[ ! -s "$BACKUP" ]]; then
  rm -f "$BACKUP"
  echo "Database backup is empty. No migration was applied." >&2
  exit 1
fi

DB=("${COMPOSE[@]}" exec -T db sh -lc 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"')
for migration in \
  sql/upgrade_commerce_operations.sql \
  sql/upgrade_after_sales_warranty.sql \
  sql/upgrade_returns_inventory_finance.sql \
  sql/upgrade_after_sales_separate_flows.sql; do
  echo "Applying $migration"
  "${DB[@]}" < "$migration"
done

echo "Verifying after-sales table and finance columns..."
"${COMPOSE[@]}" exec -T db sh -lc \
  'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE" -e "SHOW COLUMNS FROM yeu_cau_doi_tra;"'

echo "After-sales migrations completed. Backup: $BACKUP"
echo "Next: docker compose -f compose.production.yaml up -d --build web"
