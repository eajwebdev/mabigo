# Sourced by build-assets.sh (developer PC) and install.sh (server).
# Prints one hash of every file that shapes the built CSS/JS, so the server can tell whether the
# committed public-build/ matches the code it was cloned with. Git normalizes line endings before
# hashing, so a Windows checkout (CRLF) and the Linux server (LF) give the same value.
mabigo_assets_fingerprint() {
    git ls-files -co --exclude-standard -- resources vite.config.js package.json package-lock.json composer.lock \
        | LC_ALL=C sort \
        | while IFS= read -r f; do printf '%s %s\n' "$(git hash-object -- "$f")" "$f"; done \
        | git hash-object --stdin
}
