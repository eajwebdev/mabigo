#!/usr/bin/env bash
# Builds a ready-to-upload zip of mabigo-api for shared hosting (Hostinger hPanel and similar),
# where the server has PHP and MySQL/MariaDB but no Node.js, Supervisor or Reverb.
#
# Run from mabigo-api/ on the developer PC (Git Bash), with php, composer, npm and python on PATH:
#   bash deploy/shared-hosting/build-bundle.sh [output-dir]      default: ../../mabigo-release
#
# The zip holds the app with vendor/ (no dev packages) and the admin assets built WITHOUT a
# Reverb key, so the admin pages refresh by polling. It never contains .env, logs or uploads.
set -euo pipefail

cd "$(dirname "$0")/../.."
API_DIR=$(pwd)
OUT=$(mkdir -p "${1:-../../mabigo-release}" && cd "${1:-../../mabigo-release}" && pwd)
STAMP=$(date +%Y%m%d-%H%M)
STAGE="$OUT/mabigo-api-$STAMP"
ZIP="$OUT/mabigo-api-$STAMP.zip"

echo "==> Copying app files to $STAGE"
mkdir -p "$STAGE"
git ls-files -co --exclude-standard -z . \
  | grep -zvE '^(tests/|node_modules/|\.env$|\.env\.backup|storage/logs/.+\.log$)' \
  | xargs -0 -I{} cp --parents "{}" "$STAGE/"

echo "==> Building admin assets for polling mode (no Reverb key)"
VITE_REVERB_APP_KEY= VITE_REVERB_HOST= npm run build --silent
LOCAL_KEY=$(grep -E '^REVERB_APP_KEY=' .env 2>/dev/null | cut -d= -f2- | tr -d '"' || true)
if [ -n "$LOCAL_KEY" ] && grep -rqF "$LOCAL_KEY" public/build; then
  echo "!! The local Reverb key ended up in the build; aborting." >&2
  npm run build --silent
  exit 1
fi
rm -rf "$STAGE/public/build" && cp -r public/build "$STAGE/public/build"
echo "==> Rebuilding local dev assets (with your local Reverb key)"
npm run build --silent

echo "==> Installing PHP packages without dev tools"
(cd "$STAGE" && composer install --no-dev --prefer-dist --no-interaction --no-progress --optimize-autoloader --quiet)
rm -f "$STAGE/public/hot" "$STAGE/bootstrap/cache/"*.php

echo "==> Zipping"
python - "$STAGE" "$ZIP" <<'PY'
import os, sys, zipfile
src, dst = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as z:
    for root, dirs, files in os.walk(src):
        rel_root = os.path.relpath(root, src)
        if not files and not dirs:  # keep empty folders (storage skeleton)
            z.write(root, rel_root.replace(os.sep, "/") + "/")
        for f in files:
            p = os.path.join(root, f)
            z.write(p, os.path.relpath(p, src).replace(os.sep, "/"))
PY
rm -rf "$STAGE"
echo "==> Done: $ZIP ($(du -h "$ZIP" | cut -f1))"
