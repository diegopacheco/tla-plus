#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/common.sh"

log "setup started"

require java
require mvn
require curl
require lsof

if [ ! -s "$TLA_JAR" ]; then
  mkdir -p "$TOOLS"
  curl -fsSL -o "$TLA_JAR.tmp" "$TLA_URL" || fail "could not download $TLA_URL"
  mv "$TLA_JAR.tmp" "$TLA_JAR"
fi
log "tla2tools ready"

"$SCRIPTS/build-all.sh"

log "setup done"
