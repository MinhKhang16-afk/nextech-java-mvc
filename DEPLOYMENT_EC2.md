# NEXTECH EC2 deployment runbook

This runbook is for the isolated production stack in `compose.production.yaml`. It does not reuse the Codespaces development database or its Docker volumes.

## Target environment

- AWS Region: Asia Pacific (Singapore), `ap-southeast-1`
- EC2: Graviton/ARM64 instance, Ubuntu Server 24.04 LTS ARM64
- Runtime: Docker Engine + Docker Compose plugin
- Application: Spring Boot 4.2.1 / Java 21
- Database: MySQL 8.4.13 LTS
- Reverse proxy: Caddy on the EC2 host
- Persistent data: Docker named volumes `nextech_mysql_data` and `nextech_upload_data`

## Network rules

Allow inbound:
- TCP 22 from the administrator's current public IP only.
- TCP 80 from the Internet for the initial HTTP demo.
- TCP 443 from the Internet when HTTPS is configured.

Do not expose TCP 3306, 33060, or 8080 in the EC2 Security Group. The production Compose file publishes the Spring Boot port only on `127.0.0.1:8080`; MySQL has no published host port.

## Host preparation

Install Docker Engine using Docker's official Ubuntu APT repository and install the Compose plugin. Confirm:

```bash
docker --version
docker compose version
```

Clone the release branch/tag only after its checks are green:

```bash
sudo mkdir -p /opt/nextech
sudo chown ubuntu:ubuntu /opt/nextech
cd /opt/nextech
git clone --depth 1 --branch feature/ec2-readiness https://github.com/MinhKhang16-afk/nextech-java-mvc.git
cd nextech-java-mvc
```

Do not deploy the draft feature branch to a public host until the release checklist is signed off.

## Environment configuration

```bash
cp .env.example .env
nano .env
chmod 600 .env
```

Set unique, randomly generated values for `MYSQL_ROOT_PASSWORD`, `MYSQL_PASSWORD`, and `APP_ADMIN_PASSWORD`. Do not use the example values.

Set:
- `APP_PUBLIC_BASE_URL=http://YOUR_EC2_PUBLIC_IP` for the temporary IP-based demo.
- `SESSION_COOKIE_SECURE=false` while the site is HTTP-only.
- `MAIL_ENABLED=false` until SMTP is configured.
- Leave `GEMINI_API_KEY` empty to keep AI disabled (the production Compose file automatically leaves Spring AI's ChatClient and provider auto-configuration off).
- `THYMELEAF_CACHE=true` for the production runtime.

When a domain and HTTPS are configured, update `APP_PUBLIC_BASE_URL` to the HTTPS origin and set `SESSION_COOKIE_SECURE=true`. To enable Gemini, add a valid `GEMINI_API_KEY` to `.env`; Compose automatically selects the Google GenAI provider and enables the ChatClient. Do not use password-reset email over plain HTTP with real customer accounts.

## Start and verify

Validate the Compose model:

```bash
docker compose -f compose.production.yaml config --quiet
```

Build and start:

```bash
docker compose -f compose.production.yaml up -d --build
docker compose -f compose.production.yaml ps
docker compose -f compose.production.yaml logs --tail=120 web db
curl -I http://127.0.0.1:8080/
```

Configure Caddy on the host to reverse-proxy HTTP traffic to `127.0.0.1:8080`. For the initial IP-only demo, use:

```caddyfile
:80 {
    encode gzip
    reverse_proxy 127.0.0.1:8080
}
```

Then open `http://YOUR_EC2_PUBLIC_IP` in a browser.

## Apply after-sales migrations to an existing production volume

The SQL files mounted under `/docker-entrypoint-initdb.d` run only when MySQL initializes an empty data directory. They are **not** replayed automatically when an existing production volume is reused. If the after-sales screen returns HTTP 500 after an application update, check the application logs for a missing `yeu_cau_doi_tra` table or missing finance columns.

From the repository root on EC2, run the migration helper:

```bash
chmod +x scripts/apply_after_sales_migrations.sh
./scripts/apply_after_sales_migrations.sh
```

The helper first creates a gzip database backup in `backups/`, then applies these migrations in dependency order: commerce operations (creates the request table), warranty status, return/defective-stock finance columns, and separate exchange/return/warranty statuses. It does not delete existing order, customer, request, or product rows. Review the backup file before proceeding.

Then rebuild only the web application:

```bash
docker compose -f compose.production.yaml up -d --build web
docker compose -f compose.production.yaml logs --tail=120 web
```

Do not run `docker compose down -v`, and do not delete the MySQL volume.

## Backups

Create a private backup folder and dump the database:

```bash
umask 077
mkdir -p /opt/nextech/backups
backup="/opt/nextech/backups/nextech_$(date +%Y%m%d_%H%M%S).sql.gz"
docker compose -f compose.production.yaml exec -T db sh -lc \
  'exec mysqldump --single-transaction --routines --triggers --events --no-tablespaces -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"' \
  | gzip > "$backup"
ls -lh "$backup"
```

Back up uploaded files separately:

```bash
docker run --rm \
  -v nextech_upload_data:/data:ro \
  -v /opt/nextech/backups:/backup \
  alpine sh -c 'tar czf /backup/nextech_uploads_$(date +%Y%m%d_%H%M%S).tar.gz -C /data .'
```

A backup is not considered validated until a restore has been rehearsed on a separate test volume/instance and the restored site is checked.

## Stop and restart for demo-only use

To stop EC2 while preserving persistent EBS and Docker volumes, use **EC2 Instance state → Stop instance**. Do not terminate the instance and do not delete its EBS volume.

After starting EC2 again, obtain its current public IPv4 address. If using the temporary IP URL, update `APP_PUBLIC_BASE_URL` before enabling password-reset email. The public IPv4 address may change after stop/start when no Elastic IP is attached.

## Safe maintenance

- Application-only update: pull the approved release commit, then run `docker compose -f compose.production.yaml up -d --build web`.
- Inspect logs with `docker compose -f compose.production.yaml logs --tail=150 web db`.
- Do not use `docker compose down -v` on a production host.
- Do not change MySQL major/minor image tags on a volume with existing data without a verified database backup and a rehearsed upgrade/restore plan.
- Keep the EC2 Security Group closed to ports 3306, 33060, and 8080.

## Release gate

Do not deploy until all three GitHub Actions jobs pass on the exact release commit:
1. Maven unit tests and package.
2. Linux ARM64 Docker image build.
3. Fresh MySQL 8.4 production Compose smoke test, including schema, triggers, and route checks.

Also complete the manual customer/admin workflows and a database/upload backup-and-restore rehearsal.
