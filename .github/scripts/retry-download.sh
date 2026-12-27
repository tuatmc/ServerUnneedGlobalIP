#!/usr/bin/env bash
# Runs a command again if it failed while a repository was not answering.
# Other errors fail at once. Exits with 75 if the repository did not answer in the last attempt either.
set -u
transient='Failed to download|UnknownHostException|SSLHandshakeException|HttpTimeoutException|HttpConnectTimeoutException|SocketTimeoutException|java\.net\.ConnectException|Connection reset|status code (408|429|5[0-9]{2})'
attempts=3
pause=${RETRY_PAUSE:-30}
log=$(mktemp)
trap 'rm -f "$log"' EXIT

for ((attempt = 1; ; attempt++)); do
  "$@" 2>&1 | tee "$log"
  status=${PIPESTATUS[0]}
  if [ "$status" = 0 ] || ! grep -qE "$transient" "$log"; then exit "$status"; fi
  if [ "$attempt" = "$attempts" ]; then exit 75; fi
  echo "::warning::A download failed in attempt $attempt of $attempts, trying again in $pause seconds"
  sleep "$pause"
  pause=$((pause * 2))
done
