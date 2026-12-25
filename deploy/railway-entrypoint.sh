#!/bin/sh
set -eu

CERT_PATH="${PGSSLROOTCERT:-/app/certs/aiven-pg-ca.pem}"
if [ -n "${AIVEN_PG_CA_CERT:-}" ]; then
  mkdir -p "$(dirname "$CERT_PATH")"
  printf '%b\n' "$AIVEN_PG_CA_CERT" > "$CERT_PATH"
  chmod 600 "$CERT_PATH"
fi

exec java \
  -Xms128m \
  -Xmx224m \
  -XX:MaxMetaspaceSize=160m \
  -XX:ReservedCodeCacheSize=48m \
  -Xss256k \
  -XX:+UseG1GC \
  -XX:MaxGCPauseMillis=100 \
  -XX:+ExitOnOutOfMemoryError \
  -jar /app/app.jar
