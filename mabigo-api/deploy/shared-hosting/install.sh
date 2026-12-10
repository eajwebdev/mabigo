#!/usr/bin/env bash
# MabiGo on shared hosting (Hostinger hPanel, SSH). Installs on the first run and updates on
# every later run. Safe to run again at any time.
#
# First install:
#   cd ~ && git clone https://github.com/eajwebdev/mabigo.git mabigo
#   bash ~/mabigo/mabigo-api/deploy/shared-hosting/install.sh ~/domains/lgu-mabinay.com/public_html/mabigo
#     (1st run creates .env and stops: fill it in, then run the same command again)
#
# Update:
#   cd ~/mabigo && git pull && bash mabigo-api/deploy/shared-hosting/install.sh
#
# The clone stays OUTSIDE public_html. Only mabigo-api/public/ is linked into the web folder,
# so .env, the source code and the Android project can never be downloaded.
# A different PHP binary: PHP=/opt/alt/php84/usr/bin/php bash .../install.sh
set -euo pipefail

cd "$(dirname "$0")/../.."
API_DIR=$(pwd -P)
WEB_DIR=${1:-}
TEMPLATE=deploy/shared-hosting/env.production.example

say() { printf '\n==> %s\n' "$*"; }
die() { printf '\n!! %s\n' "$*" >&2; exit 1; }

# ---------- PHP 8.3 or newer ----------
find_php() {
    local c
    for c in "${PHP:-}" php /opt/alt/php84/usr/bin/php /opt/alt/php83/usr/bin/php php8.4 php8.3; do
        [ -n "$c" ] && command -v "$c" >/dev/null 2>&1 || continue
        if "$c" -r 'exit(PHP_VERSION_ID >= 80300 ? 0 : 1);' 2>/dev/null; then command -v "$c"; return 0; fi
    done
    return 1
}
PHP=$(find_php) || die "PHP 8.3 or newer not found. In hPanel > Advanced > PHP Configuration choose 8.4, or run: PHP=/path/to/php8.4 bash $0"
say "PHP $("$PHP" -r 'echo PHP_VERSION;') ($PHP)"
artisan() { "$PHP" artisan "$@"; }

# ---------- .env ----------
if [ ! -f .env ]; then
    cp "$TEMPLATE" .env
    chmod 600 .env
    cat <<EOF

==> Created $API_DIR/.env from the production template.

Fill in these values on the server (nano $API_DIR/.env), then run this script again:
  DB_CONNECTION                          mariadb, or mysql if phpMyAdmin says MySQL
  DB_DATABASE, DB_USERNAME, DB_PASSWORD  from hPanel > Databases > Management
  ADMIN_EMAIL, ADMIN_PASSWORD            the first super admin (erase the password afterwards)
  SMS_API_KEY                            optional now; it can also be set in Admin > Settings
Never paste these values in chat, email or git.
EOF
    exit 0
fi
envval() { grep -E "^$1=" .env | tail -n 1 | cut -d= -f2- | sed -e 's/^"\(.*\)"$/\1/' -e "s/^'\(.*\)'$/\1/"; }
for key in DB_DATABASE DB_USERNAME DB_PASSWORD; do
    [ -n "$(envval "$key")" ] || die "$key is empty in .env. Fill it in (nano $API_DIR/.env) and run this script again."
done

# ---------- Maintenance mode while updating ----------
WENT_DOWN=0
finish() {
    if [ "$WENT_DOWN" = 1 ]; then artisan up >/dev/null 2>&1 || true; fi
}
trap finish EXIT
if [ -f vendor/autoload.php ] && [ -n "$(envval APP_KEY)" ]; then
    say "Maintenance mode on (the apps retry automatically)"
    artisan down --retry=15 >/dev/null 2>&1 && WENT_DOWN=1 || true
fi

# ---------- PHP packages ----------
run_composer() {
    local bin
    bin=$(command -v composer2 || command -v composer || true)
    if [ -n "$bin" ] && head -n 1 "$bin" | grep -q '^#!.*php'; then
        COMPOSER_MEMORY_LIMIT=-1 "$PHP" "$bin" "$@"
    elif [ -n "$bin" ]; then
        COMPOSER_MEMORY_LIMIT=-1 PATH="$(dirname "$PHP"):$PATH" "$bin" "$@"
    else
        local phar="$HOME/.mabigo-composer.phar"
        if [ ! -f "$phar" ]; then
            say "Downloading Composer"
            curl -fsSL https://getcomposer.org/download/latest-stable/composer.phar -o "$phar.tmp"
            local want got
            want=$(curl -fsSL https://getcomposer.org/download/latest-stable/composer.phar.sha256sum | cut -d' ' -f1)
            got=$(sha256sum "$phar.tmp" | cut -d' ' -f1)
            [ -n "$want" ] && [ "$want" = "$got" ] || { rm -f "$phar.tmp"; die "Composer download failed its checksum."; }
            mv "$phar.tmp" "$phar"
        fi
        COMPOSER_MEMORY_LIMIT=-1 "$PHP" "$phar" "$@"
    fi
}
say "Installing PHP packages (no dev tools)"
run_composer install --no-dev --prefer-dist --no-interaction --no-progress --optimize-autoloader

# Old caches would hide .env changes made since the last run.
artisan config:clear >/dev/null
artisan route:clear >/dev/null
artisan view:clear >/dev/null
artisan event:clear >/dev/null

if [ -z "$(envval APP_KEY)" ]; then
    say "Generating APP_KEY"
    artisan key:generate --force
fi

# ---------- Admin and landing page CSS/JS (built on the developer PC, no Node.js here) ----------
say "Copying the prebuilt CSS/JS to public/build"
[ -f deploy/shared-hosting/public-build/manifest.json ] || die "deploy/shared-hosting/public-build is missing. On the developer PC run deploy/shared-hosting/build-assets.sh, commit, push, then git pull here."
rm -rf public/build
cp -r deploy/shared-hosting/public-build public/build
rm -f public/build/.source-fingerprint public/hot
. deploy/shared-hosting/fingerprint.sh
if [ "$(mabigo_assets_fingerprint)" != "$(cat deploy/shared-hosting/public-build/.source-fingerprint 2>/dev/null)" ]; then
    printf '\n!! WARNING: the prebuilt CSS/JS is older than the code. Pages may look wrong.\n!! On the developer PC run deploy/shared-hosting/build-assets.sh, commit, push, then git pull here.\n' >&2
fi

# ---------- Database ----------
say "Updating the database"
artisan migrate --force

barangays=$("$PHP" -r '
    require "vendor/autoload.php";
    $app = require "bootstrap/app.php";
    $app->make(Illuminate\Contracts\Console\Kernel::class)->bootstrap();
    echo App\Models\Barangay::query()->count();
')
if [ "$barangays" = "0" ]; then
    [ -n "$(envval ADMIN_EMAIL)" ] && [ -n "$(envval ADMIN_PASSWORD)" ] \
        || die "First install: set ADMIN_EMAIL and ADMIN_PASSWORD in .env, then run this script again."
    say "First install: adding settings, barangays, fares and the super admin"
    artisan db:seed --force
else
    # Never re-seed: it would overwrite the LGU's own barangays and settings.
    if [ -n "$(envval ADMIN_PASSWORD)" ]; then artisan db:seed --class=SuperAdminSeeder --force; fi
fi

# ---------- Files and caches ----------
[ -e public/storage ] || artisan storage:link
chmod -R u+rwX,g+rwX storage bootstrap/cache
say "Caching config, routes and views"
artisan optimize
artisan queue:restart

# ---------- Web folder -> mabigo-api/public ----------
link_web() {
    local web=${1%/} target="$API_DIR/public" entry
    case "$(basename "$web")" in
        public_html|www|htdocs) die "Refusing to replace $web itself (it may hold another website). Pass the subdomain's own folder, e.g. ~/domains/lgu-mabinay.com/public_html/mabigo" ;;
    esac
    case "$API_DIR/" in "$web"/*) die "The web folder cannot contain the MabiGo clone. Clone into your home folder instead." ;; esac

    if [ -L "$web" ]; then
        if [ "$(readlink -f "$web")" = "$(readlink -f "$target")" ]; then
            say "Web folder already points to MabiGo: $web"
            return
        fi
        rm -f "$web"   # removes the link only, never what it pointed to
    elif [ -d "$web" ]; then
        # A new hPanel subdomain folder only holds a placeholder page. Anything else: stop.
        for entry in "$web"/* "$web"/.[!.]*; do
            [ -e "$entry" ] || continue
            case "$(basename "$entry")" in
                default.php|index.html|index.php|.htaccess|.well-known) ;;
                *) die "$web holds other files ($(basename "$entry")). Check it is the right folder, move its files away, and run again." ;;
            esac
        done
        local backup
        backup="$web.before-mabigo-$(date +%Y%m%d%H%M%S)"
        mv "$web" "$backup"
        say "Moved hPanel's placeholder folder to $backup (delete it once the site works)"
    elif [ -e "$web" ]; then
        die "$web exists and is not a folder."
    fi
    mkdir -p "$(dirname "$web")" || die "Cannot create $(dirname "$web")."
    ln -s "$target" "$web" || die "Could not link $web -> $target. Create the link in hPanel's File Manager or ask Hostinger support."
    [ -L "$web" ] || die "$web is not a link after ln -s. Ask Hostinger support whether symbolic links are allowed."
    say "Linked $web -> $target"
}
WEB_NOTE=storage/app/.mabigo-web-folder   # remembers the linked folder for later runs
if [ -n "$WEB_DIR" ]; then
    link_web "$WEB_DIR"
    printf '%s\n' "${WEB_DIR%/}" > "$WEB_NOTE"
fi

# ---------- Done ----------
trap - EXIT
finish
URL=$(envval APP_URL)
cat <<EOF

==> MabiGo is installed: $URL   (admin: $URL/admin)

One-time steps if not done yet:
  * hPanel > Advanced > Cron Jobs, every minute (* * * * *):
      $PHP $API_DIR/artisan schedule:run >> /dev/null 2>&1
  * Erase the ADMIN_PASSWORD value in .env after your first login, then: $PHP artisan config:cache
  * Publish the apps in Admin > App Updates, or: $PHP artisan mabigo:publish-apk passenger <file.apk>   (and: driver <file.apk>)
  * Check everything: $PHP artisan mabigo:preflight
EOF
if [ ! -L "$(cat "$WEB_NOTE" 2>/dev/null || echo /nonexistent)" ]; then
    echo "  * The site is not linked to a web folder yet. Run again with the subdomain folder, e.g.:"
    echo "      bash $API_DIR/deploy/shared-hosting/install.sh ~/domains/lgu-mabinay.com/public_html/mabigo"
fi
