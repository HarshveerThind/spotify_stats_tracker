#!/bin/bash
# Installed on the server as the forced command for the GitHub deployment key.
set -euo pipefail
umask 077
base=/home/ubuntu/trackstack
mkdir -p "$base/releases" "$base/backups"
exec 9>"$base/deploy.lock"
flock -w 900 9
incoming=$(mktemp -d "$base/releases/incoming.XXXXXX")
trap 'rm -rf -- "$incoming"' EXIT
cat > "$incoming/bundle.tar.gz"
python3 - "$incoming" <<'PY'
import pathlib, sys, tarfile
root = pathlib.Path(sys.argv[1])
with tarfile.open(root / 'bundle.tar.gz') as archive:
    members = archive.getmembers()
    expected = {'image.tar.gz', 'source.tar.gz', 'revision'}
    if len(members) != 3 or {m.name for m in members} != expected or any(not m.isfile() for m in members):
        raise SystemExit('Invalid release bundle')
    archive.extractall(root, filter='data')
PY
revision=$(cat "$incoming/revision")
[[ "$revision" =~ ^[0-9a-f]{40}$ ]] || { echo 'Invalid commit ID'; exit 1; }
release="$base/releases/$revision"
previous="$base"
if [[ -L "$base/current" ]]; then previous=$(readlink -f "$base/current"); fi
if [[ "$previous" == "$release" ]]; then echo "Already running $revision"; exit 0; fi
if [[ -e "$release" ]]; then echo 'Removing a previous unsuccessful attempt'; rm -rf -- "$release"; fi
mkdir "$release"
python3 - "$incoming/source.tar.gz" "$release" <<'PY'
import sys, tarfile
with tarfile.open(sys.argv[1]) as archive:
    archive.extractall(sys.argv[2], filter='data')
PY
printf 'APP_IMAGE=trackstack:%s\n' "$revision" > "$release/.image.env"
ln -s "$base/.env.production" "$release/.env.production"
cp -a "$base/deploy/certs/." "$release/deploy/certs/"
gzip -dc "$incoming/image.tar.gz" | sudo docker image load

compose_at() {
    local directory=$1
    shift
    local extra=()
    if [[ -f "$directory/.image.env" ]]; then extra=(--env-file "$directory/.image.env"); fi
    sudo docker compose --project-directory "$directory" --env-file "$base/.env.production" "${extra[@]}" \
        -f "$directory/compose.production.yml" -f "$directory/compose.production-db.yml" "$@"
}
healthy() {
    for attempt in {1..36}; do
        if compose_at "$1" exec -T proxy wget -q -O /dev/null http://backend:5000/api/health; then return 0; fi
        sleep 5
    done
    return 1
}
compose_at "$release" config --quiet
# This backup stays private on the server; it is not an off-server backup.
compose_at "$previous" exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc --no-owner --no-acl' \
    > "$base/backups/before-$(date -u +%Y%m%dT%H%M%SZ)-$revision.dump"

if compose_at "$release" up -d --no-build --no-deps backend proxy && healthy "$release"; then
    ln -sfn "$release" "$base/current"
    printf '%s\n' "$revision" > "$base/deployed-commit"
    # Keep the forced command current for subsequent releases.
    sudo install -m 0755 "$release/deploy/receive-release.sh" /usr/local/lib/trackstack/receive-release.sh
    echo "Deployment healthy: $revision"
else
    echo 'New version failed health checks. Restoring the previous application.'
    compose_at "$previous" up -d --no-build --no-deps backend proxy
    healthy "$previous" || echo 'Previous version also failed its health check; inspect server logs.'
    exit 1
fi
