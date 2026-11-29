#!/usr/bin/env bash
# Zero-downtime deploy for MabiGo (Prompt 12).
#
# Layout on the server:
#   /var/www/mabigo-api/releases/<timestamp>/   one folder per deploy
#   /var/www/mabigo-api/shared/.env             production settings (never in git)
#   /var/www/mabigo-api/shared/storage/         logs, private driver documents, public thumbnails
#   /var/www/mabigo-api/current -> releases/<timestamp>   (Nginx + Supervisor point here)
#
# Usage (as the deploy user, which must be able to run `sudo supervisorctl`):
#   bash deploy/deploy.sh [git-ref]        default ref: main
set -euo pipefail

APP=/var/www/mabigo-api
REPO=${MABIGO_REPO:-https://github.com/eajwebdev/mabigo.git}
REF=${1:-main}
KEEP=5
RELEASE="$APP/releases/$(date +%Y%m%d%H%M%S)"

echo "==> Cloning $REF into $RELEASE"
SRC=$(mktemp -d "$APP/src.XXXXXX")
git clone --depth 1 --branch "$REF" "$REPO" "$SRC"
# The GitHub repo holds the whole project; the server only needs mabigo-api/.
mv "$SRC/mabigo-api" "$RELEASE"
rm -rf "$SRC"
cd "$RELEASE"

echo "==> Linking shared .env and storage"
rm -rf storage
ln -s "$APP/shared/storage" storage
ln -s "$APP/shared/.env" .env

echo "==> Installing PHP dependencies"
composer install --no-dev --prefer-dist --no-interaction --no-progress --optimize-autoloader

echo "==> Building admin panel assets"
npm ci --no-audit --no-fund
npm run build
rm -rf node_modules

echo "==> Migrating (maintenance window is only the migration itself)"
php artisan migrate --force

echo "==> Caching config, routes, views, events"
php artisan config:cache
php artisan route:cache
php artisan view:cache
php artisan event:cache
php artisan storage:link || true

echo "==> Switching current -> new release"
ln -sfn "$RELEASE" "$APP/current.tmp"
mv -Tf "$APP/current.tmp" "$APP/current"

echo "==> Reloading PHP-FPM, queue, Reverb, scheduler"
sudo systemctl reload php8.4-fpm
php "$APP/current/artisan" queue:restart
php "$APP/current/artisan" reverb:restart || true
sudo supervisorctl restart mabigo:mabigo-scheduler

echo "==> Health check"
curl -fsS https://api.example.ph/api/v1/health && echo

echo "==> Removing old releases (keeping $KEEP)"
ls -1dt "$APP"/releases/* | tail -n +$((KEEP + 1)) | xargs -r rm -rf

echo "Deployed $REF to $RELEASE"
