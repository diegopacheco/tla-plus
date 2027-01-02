#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/common.sh"

log "setup started"

require java
require mvn
require curl
require lsof
require podman
require podman-compose

if [ ! -s "$TLA_JAR" ]; then
  mkdir -p "$TOOLS"
  curl -fsSL -o "$TLA_JAR.tmp" "$TLA_URL" || fail "could not download $TLA_URL"
  mv "$TLA_JAR.tmp" "$TLA_JAR"
fi
log "tla2tools ready"

podman-compose pull >"$LOGS/setup-pull.log" 2>&1 || fail "podman-compose pull failed, see $LOGS/setup-pull.log"

"$SCRIPTS/build-all.sh"

log "setup done"
