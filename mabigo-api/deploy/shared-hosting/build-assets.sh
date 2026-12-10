#!/usr/bin/env bash
# Developer PC only. Builds the admin and landing page CSS/JS for the shared-hosting server
# (polling mode: no Reverb key) into deploy/shared-hosting/public-build/. That folder is committed,
# so the server needs no Node.js: install.sh copies it to public/build after git clone / git pull.
#
# Run it after any change under resources/ (views, CSS, JS) or to the npm/composer packages,
# then commit public-build/ together with that change:
#   cd mabigo-api && bash deploy/shared-hosting/build-assets.sh
set -euo pipefail

cd "$(dirname "$0")/../.."
OUT=deploy/shared-hosting/public-build
. deploy/shared-hosting/fingerprint.sh

echo "==> Building assets for polling mode (no Reverb key)"
VITE_REVERB_APP_KEY= VITE_REVERB_HOST= VITE_REVERB_PORT= VITE_REVERB_SCHEME= npm run build --silent

LOCAL_KEY=$(grep -E '^REVERB_APP_KEY=' .env 2>/dev/null | cut -d= -f2- | tr -d '"' || true)
if [ -n "$LOCAL_KEY" ] && grep -rqF "$LOCAL_KEY" public/build; then
    echo "!! The local Reverb key ended up in the build; aborting." >&2
    npm run build --silent
    exit 1
fi

rm -rf deploy/shared-hosting/public-build
cp -r public/build "$OUT"
mabigo_assets_fingerprint > "$OUT/.source-fingerprint"
echo "==> Server assets written to $OUT ($(du -sh "$OUT" | cut -f1))"

echo "==> Rebuilding local dev assets (with your local Reverb key)"
npm run build --silent

echo "Done. Commit $OUT together with your change."
