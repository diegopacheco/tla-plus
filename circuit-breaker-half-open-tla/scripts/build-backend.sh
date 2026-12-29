#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/common.sh"

require mvn
( cd "$APP_DIR" && mvn -q -DskipTests package ) || fail "app build failed"
log "app built"
