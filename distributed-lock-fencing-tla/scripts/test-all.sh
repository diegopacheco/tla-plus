#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/common.sh"

"$SCRIPTS/model-check-test.sh"
"$SCRIPTS/integration-test.sh"
log "all tests passed, TLC traces in app/target/tlc/"
