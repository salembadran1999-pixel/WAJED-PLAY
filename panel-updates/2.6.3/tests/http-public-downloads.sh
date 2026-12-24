#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
php tests/public-downloads.php
php -S 127.0.0.1:18765 -t . >/tmp/wajed-public-http.log 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
for i in {1..30}; do if curl -fsS http://127.0.0.1:18765/download.php >/tmp/wajed-page; then break; fi; sleep 1; done
grep -q '1.2' /tmp/wajed-page
curl -fsS -D /tmp/wajed-headers http://127.0.0.1:18765/get-apk.php -o /tmp/wajed-full
test "$(wc -c </tmp/wajed-full)" = 1024
grep -q '^2222222222' /tmp/wajed-full
curl -fsS -D /tmp/wajed-range -H 'Range: bytes=20-29' http://127.0.0.1:18765/get-apk.php -o /tmp/wajed-part
grep -q '206 Partial Content' /tmp/wajed-range
test "$(wc -c </tmp/wajed-part)" = 10
test "$(curl -s -o /dev/null -w '%{http_code}' -H 'Range: bytes=1024-' http://127.0.0.1:18765/get-apk.php)" = 416
curl -fsSI http://127.0.0.1:18765/get-apk.php | grep -i 'Content-Length: 1024'
php -r 'require "services/PublicDownloads.php"; $db=PublicDownloads::db(); if((int)PublicDownloads::stats($db)["today"]!==2)exit(1); PublicDownloads::save($db,false,PublicDownloads::PACKAGES[0],"12345");'
test "$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:18765/get-apk.php)" = 404
echo 'HTTP download, resume, counting and stop passed'
