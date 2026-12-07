# Deploy on AWS

## Current deployment

- Website: https://trackstack.18.222.33.89.sslip.io/
- AWS region: `us-east-2` (Ohio), Lightsail instance `trackstack`.
- Static IP: `18.222.33.89`, allocation `trackstack-ip`.
- Plan: `small_3_0`, 2 GB RAM, 60 GB disk, US$12/month before extras.
- Server application directory: `/home/ubuntu/trackstack`; the active automated release is linked at `/home/ubuntu/trackstack/current`.
- Database: PostgreSQL 16 on the same server, in `spotify_stats_tracker_pgdata`; it has no public port.
- Initial migration: copied the existing local database, including 50 captured plays, on December 7, 2026. The local database was preserved.
- Background collection: enabled every 15 minutes. Automatic off-server backups are not configured.

The local production settings are in the ignored root `.env.production`; the server has its own copy. Keep the SSH private key and production settings private. The initial deployment steps below describe how to recreate the setup on a new server.

## Automatic deployment

Push changes to **`master`** to update the website. The [Deploy to AWS workflow](https://github.com/HarshveerThind/spotify_stats_tracker/actions/workflows/deploy.yml) can also be run manually on `master`. A push to another branch runs CI without changing production.

GitHub builds the existing Dockerfile, tags the image with the commit SHA, and transfers the image and source to Lightsail. The server creates a private PostgreSQL dump, replaces only the application and HTTPS proxy containers, and checks application health. The database container and named data volume stay in place. A deployment causes a brief restart and signs out browser sessions.

If startup or the health check fails, the receiver restores the previous application version and marks the workflow failed. This does **not** reverse database migrations; future migrations must remain compatible with the previous app version. Database dumps are saved under `/home/ubuntu/trackstack/backups` on the same server; off-server backups are still not configured. Release images, source directories and dumps currently remain available for manual recovery; review disk usage as deployments accumulate.

The server stores successful releases in `releases/<commit SHA>`, points `current` to the active release, and records its SHA in `deployed-commit`. Production credentials remain in `/home/ubuntu/trackstack/.env.production`, outside release archives. For operations after an automatic deployment, use:

```sh
cd ~/trackstack/current
sudo docker compose --env-file .env.production --env-file .image.env -f compose.production.yml -f compose.production-db.yml ps
sudo docker compose --env-file .env.production --env-file .image.env -f compose.production.yml -f compose.production-db.yml logs --tail=100 backend
```

To undo an application change, revert its commit on `master` and push; GitHub builds and deploys that revision. Use the Actions run's logs to diagnose a failed update.

The repository uses these Actions settings:

| Setting | Purpose |
| --- | --- |
| Secret `DEPLOY_SSH_KEY` | Dedicated SSH key restricted to the server's release receiver |
| Variable `DEPLOY_HOST` | Lightsail static IPv4 address |
| Variable `DEPLOY_KNOWN_HOSTS` | Verified SSH host key, used instead of trusting a new key during deployment |
| Variable `AWS_DEPLOY_ROLE_ARN` | IAM role `trackstack-github-deploy` |

The IAM role trusts only this repository's `master` branch using GitHub OIDC, and can only open/close firewall rules on this Lightsail instance. The workflow temporarily allows its runner's IPv4 address on SSH port 22 and removes that rule in its cleanup step. No permanent AWS access key is stored on GitHub. The forced SSH command is installed at `/usr/local/lib/trackstack/receive-release.sh`; successful deployments update it from the repository. The usual local administrator SSH key is separate.

If a runner terminates before cleanup can run, remove its stale SSH CIDR from the Lightsail Networking firewall; keep your own administrative CIDR and HTTP/HTTPS rules. If the server is replaced, update the host and verified SSH host key, install the receiver and dedicated public key, and update the IAM policy to reference the new instance ARN.

## Hosting choice

Start with **one Lightsail Linux server with 2 GB RAM**. It runs the existing Spring Boot application, PostgreSQL, and Caddy for HTTPS. PostgreSQL stores data in the `spotify_stats_tracker_pgdata` Docker volume on the AWS server's disk. Your laptop can be off and scheduled collection still runs.

The public IPv4 plan is listed at **US$12/month**, before snapshots, extra transfer and tax; confirm the selected region's price before creating it. Check **AWS Billing > Credits** for your credit's applicable services and expiration. Credits do not necessarily cover every expense. [Lightsail pricing](https://aws.amazon.com/lightsail/pricing/) · [AWS credits](https://docs.aws.amazon.com/awsaccountbilling/latest/aboutv2/useconsolidatedbilling-credits.html)

## 1. Create the server and hostname

In the [Lightsail console](https://lightsail.aws.amazon.com/), create a Linux/Unix **OS Only, Ubuntu 24.04 LTS** instance with 2 GB RAM and public IPv4. Use the region enabled for your AWS project; this deployment uses **US East (Ohio), `us-east-2`**. Use the same region for `aws login` and deployment commands. Name the instance `trackstack`.

Attach a [static IPv4 address](https://docs.aws.amazon.com/lightsail/latest/userguide/lightsail-create-static-ip.html). Allow public TCP ports **80 and 443** in the instance's Networking firewall. Restrict SSH port 22 to your address (or use Lightsail browser SSH). Do not open ports 5000 or 5432.

A free hostname is `trackstack.<STATIC-IP>.sslip.io`, replacing `<STATIC-IP>` with the actual dotted IPv4 address. The hostname automatically resolves to that IP without registering a domain. [sslip.io](https://sslip.io/) supports HTTPS certificates for these names. Keep the static IP attached so the hostname and Spotify callback stay stable.

Connect to the instance and install Docker Engine with the Compose plugin using [Docker's Ubuntu instructions](https://docs.docker.com/engine/install/ubuntu/). The server commands below use `sudo docker`.

## 2. Build locally and transfer

Build on your computer so Maven and Node do not compete with PostgreSQL for the small server's memory. In PowerShell, from the Spring Boot checkout:

```powershell
New-Item -ItemType Directory -Force .artifacts | Out-Null
docker build --platform linux/amd64 -t trackstack:latest .
docker image save --output .artifacts/trackstack-image.tar trackstack:latest
git archive --format=tar.gz --output=.artifacts/trackstack-source.tar.gz HEAD
```

The source archive contains committed files only, excluding your `.env`, credentials and local database. Download your instance's SSH key through Lightsail, then transfer the two artifacts. Replace the key path and address:

```powershell
scp -i "C:\path\to\LightsailKey.pem" .artifacts/trackstack-image.tar .artifacts/trackstack-source.tar.gz ubuntu@YOUR_STATIC_IP:~/
```

On the Ubuntu server:

```sh
mkdir -p ~/trackstack
tar -xzf ~/trackstack-source.tar.gz -C ~/trackstack
sudo docker image load --input ~/trackstack-image.tar
cd ~/trackstack
cp deploy/.env.example .env.production
chmod 600 .env.production
nano .env.production
```

Fill in `APP_DOMAIN` with your actual hostname (no scheme or path), the Spotify client ID/secret, and a long random database password. Keep the example database URL for PostgreSQL on this server. These are production settings; your computer's `.env` stays unchanged. The image contains no credentials.

Add **`https://YOUR_HOSTNAME/callback`** to the redirect URIs in your [Spotify developer app](https://developer.spotify.com/dashboard). Keep the local callback as well if you still use the app locally.

## 3. Start and verify

Run from `~/trackstack` on the server:

```sh
sudo docker compose --env-file .env.production -f compose.production.yml -f compose.production-db.yml config --quiet
sudo docker compose --env-file .env.production -f compose.production.yml -f compose.production-db.yml up -d --no-build
sudo docker compose --env-file .env.production -f compose.production.yml -f compose.production-db.yml ps
sudo docker compose --env-file .env.production -f compose.production.yml -f compose.production-db.yml logs --tail=100 backend proxy
```

These production files are standalone: **do not combine them with `docker-compose.yml`**. Always include `--env-file .env.production`. Avoid sharing the output of `config` without `--quiet`, which can include credentials.

Caddy obtains and renews the certificate once the hostname resolves and ports 80/443 are reachable. Visit `https://YOUR_HOSTNAME/api/health`, then `https://YOUR_HOSTNAME`. Connect Spotify and choose **Sync now** for the first capture. Check the server logs after the next quarter hour to confirm background collection.

The production configuration enables sync every 15 minutes, secure session cookies, and container restart policies. It publishes only the HTTPS proxy, uses rotating container logs, and gives the JVM container a 1 GB memory limit. Run **one backend instance**: browser sessions are in memory and the scheduler has no distributed locking. Spotify grants must stay valid, and its limited recent-history API can still miss plays during gaps.

If certificate issuance fails, check the proxy logs, hostname and firewall. The free hostname service documents shared certificate rate limits; another supported hostname or your own domain may be needed. Register any changed callback with Spotify.

## 4. Keep the database safe

The AWS database starts empty. Flyway creates its existing tables automatically; local listening history is not uploaded by deploying the app. If you want that history preserved, migrate a database dump before using the hosted app.

Container restarts and normal redeployments preserve the database volume. Deleting the server or running Compose with `down -v` can delete the stored data. A volume on the same server is persistence, not a backup. Keep regular PostgreSQL dumps outside that server and enable Lightsail snapshots if their additional cost fits your budget.

To make a database dump on the Ubuntu server:

```sh
umask 077
sudo docker compose --env-file .env.production -f compose.production.yml -f compose.production-db.yml exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "spotify-stats-$(date -u +%Y%m%dT%H%M%SZ).dump"
```

Copy the dump to private storage outside the instance. It contains user history and Spotify refresh tokens, so treat it as a secret. Backup automation is not installed by these Compose files.

For updates, transfer and load the newly built image and source, preserve `.env.production`, and repeat the `up -d --no-build` command. With the same Compose project name and disk, the database is reused. Keep the previous image if you need to roll back an application update.

## Optional: separate managed PostgreSQL

**Amazon RDS for PostgreSQL** can host the database separately, with managed backups and maintenance. The app already supports it without schema changes. It has its own instance and storage charges. [RDS PostgreSQL](https://aws.amazon.com/rds/postgresql/)

For EC2, place the app and a private RDS database in the same VPC. For Lightsail, use [VPC peering to the region's default VPC](https://docs.aws.amazon.com/lightsail/latest/userguide/lightsail-how-to-set-up-vpc-peering-with-aws-resources.html). Allow database connections only from the application network and enable encrypted storage/backups.

Create a PostgreSQL 16 database named `spotify_stats`. On the application server, obtain AWS's public CA bundle:

```sh
curl --fail --silent --show-error --location https://truststore.pki.rds.amazonaws.com/global/global-bundle.pem --output deploy/certs/global-bundle.pem
```

Replace the production datasource username/password and URL:

```text
SPRING_DATASOURCE_URL=jdbc:postgresql://YOUR-RDS-ENDPOINT:5432/spotify_stats?sslmode=verify-full&sslrootcert=/app/certs/global-bundle.pem
```

The certificate directory is mounted read-only into the app. [AWS PostgreSQL TLS guidance](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/PostgreSQL.Concepts.General.SSL.html)

Start using **only** `compose.production.yml`:

```sh
sudo docker compose --env-file .env.production -f compose.production.yml up -d --no-build
```

This is an alternative setup for a new deployment. For an existing local-database deployment, stop collection and migrate a backup into RDS first; changing the connection URL alone does not move any history. Retire the old database only after verifying the migration.
