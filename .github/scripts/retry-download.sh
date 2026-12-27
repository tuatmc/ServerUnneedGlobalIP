#!/usr/bin/env bash
# Runs a command again if it failed while a repository was not answering.
# Other errors fail at once. Exits with 65 if the code does not compile.
set -u
# Gradle prints only the messages of exceptions, but its plugins print the names too
uncompiled='Compilation failed; see the compiler '
transient="Could not (GET|HEAD|get resource) '|Failed to download|UnknownHostException|SSLHandshakeException|HttpTimeoutException|HttpConnectTimeoutException|SocketTimeoutException|java\.net\.(Connect|Socket)Exception|Connection reset|Premature EOF|(status|response) code:? (408|429|5[0-9]{2})"
attempts=3
pause=${RETRY_PAUSE:-30}
log=$(mktemp)
trap 'rm -f "$log"' EXIT

for ((attempt = 1; ; attempt++)); do
  "$@" 2>&1 | tee "$log"
  status=${PIPESTATUS[0]}
  if [ "$status" = 0 ]; then exit 0; fi
  # The compiler can name the exceptions of a download too
  if grep -q "$uncompiled" "$log"; then exit 65; fi
  if [ "$attempt" = "$attempts" ] || ! grep -qE "$transient" "$log"; then exit "$status"; fi
  echo "::warning::A download failed in attempt $attempt of $attempts, trying again in $pause seconds"
  sleep "$pause"
  pause=$((pause * 2))
done
