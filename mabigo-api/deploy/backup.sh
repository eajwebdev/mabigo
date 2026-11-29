#!/usr/bin/env bash
# Nightly backup (Prompt 12): MySQL dump + private driver documents, copied OFF the
# server, 14-day retention. Cron (as root):
#   15 2 * * * /var/www/mabigo-api/current/deploy/backup.sh >> /var/log/mabigo-backup.log 2>&1
#
# Needs: rclone configured with a remote named "mabigo-backup" (e.g. Google Drive of the
# LGU, Backblaze B2 or S3) and /root/.my.cnf with the MySQL backup user's credentials.
set -euo pipefail

STAMP=$(date +%Y%m%d-%H%M)
WORK=/var/backups/mabigo
KEEP_DAYS=14
SHARED=/var/www/mabigo-api/shared
DB=${MABIGO_DB:-mabigo}
REMOTE=${MABIGO_BACKUP_REMOTE:-mabigo-backup:mabigo}

mkdir -p "$WORK"

echo "[$(date)] dumping database $DB"
mysqldump --single-transaction --routines --triggers --hex-blob "$DB" | gzip -9 > "$WORK/db-$STAMP.sql.gz"

echo "[$(date)] archiving documents"
tar -czf "$WORK/documents-$STAMP.tar.gz" -C "$SHARED/storage/app" documents public

echo "[$(date)] uploading to $REMOTE"
rclone copy "$WORK/db-$STAMP.sql.gz" "$REMOTE/db/"
rclone copy "$WORK/documents-$STAMP.tar.gz" "$REMOTE/documents/"

echo "[$(date)] pruning backups older than $KEEP_DAYS days"
find "$WORK" -type f -mtime +"$KEEP_DAYS" -delete
rclone delete --min-age "${KEEP_DAYS}d" "$REMOTE"

echo "[$(date)] done"
