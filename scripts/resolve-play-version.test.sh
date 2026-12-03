#!/usr/bin/env bash
# Covers the Play version scheme and the triggers that are allowed to publish.

set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
script="$root/scripts/resolve-play-version.sh"
workflow="$root/.github/workflows/android.yml"
repo=haactech/hechura-android

fail() {
  echo "FAIL: $*" >&2
  exit 1
}

resolve() {
  local event=$1 ref=$2 repository=$3 run=$4 name=$5
  env -i \
    PATH="$PATH" \
    HOME="${HOME:-/tmp}" \
    GITHUB_EVENT_NAME="$event" \
    GITHUB_REF="$ref" \
    GITHUB_REPOSITORY="$repository" \
    GITHUB_RUN_NUMBER="$run" \
    HECHURA_VERSION_NAME_INPUT="$name" \
    bash "$script"
}

expect_ok() {
  local want=$1
  shift
  local got
  got=$(resolve "$@") || fail "expected exit 0 for: $*"
  [[ "$got" == "$want" ]] || fail "want [$want] got [$got] for: $*"
}

expect_fail() {
  local needle=$1
  shift
  local got code
  set +e
  got=$(resolve "$@" 2>&1)
  code=$?
  set -e
  [[ "$code" -ne 0 ]] || fail "expected failure for: $*"
  [[ "$got" == *"$needle"* ]] || fail "error [$got] does not contain [$needle] for: $*"
}

expect_ok 'publish=false' push refs/heads/main "$repo" 12 ''
expect_ok 'publish=false' pull_request refs/pull/4/merge "$repo" 12 ''
expect_ok 'publish=false' pull_request refs/tags/v0.2.0 "$repo" 12 ''
expect_ok 'publish=false' push refs/tags/vanilla "$repo" 12 ''
expect_ok 'publish=false' push refs/tags/v "$repo" 12 ''
expect_ok 'publish=false' push refs/tags/V0.2.0 "$repo" 12 ''
expect_ok 'publish=false' push refs/tags/v0.2.0 someone/hechura-android 12 ''
expect_ok 'publish=false' workflow_dispatch refs/heads/main someone/hechura-android 12 ''
expect_ok 'publish=false' workflow_dispatch refs/heads/main '' 12 ''

expect_ok $'publish=true\nversion_code=2\nversion_name=0.2.0' \
  push refs/tags/v0.2.0 "$repo" 1 ''
expect_ok $'publish=true\nversion_code=41\nversion_name=0.2.0' \
  push refs/tags/v0.2.0 "$repo" 40 ''
expect_ok $'publish=true\nversion_code=15\nversion_name=1.2.3-rc.1' \
  push refs/tags/v1.2.3-rc.1 "$repo" 14 ''
expect_ok $'publish=true\nversion_code=3\nversion_name=1' \
  push refs/tags/v1 "$repo" 2 ''

expect_ok $'publish=true\nversion_code=41\nversion_name=0.3.0' \
  workflow_dispatch refs/heads/main "$repo" 40 '0.3.0'
expect_ok $'publish=true\nversion_code=41\nversion_name=0.3.0' \
  workflow_dispatch refs/heads/main "$repo" 40 '  0.3.0  '
expect_ok $'publish=true\nversion_code=41\nversion_name=0.1.41' \
  workflow_dispatch refs/heads/main "$repo" 40 ''
expect_ok $'publish=true\nversion_code=41\nversion_name=0.1.41' \
  workflow_dispatch refs/tags/v9.9.9 "$repo" 40 ''

expect_fail 'positive integer' workflow_dispatch refs/heads/main "$repo" '' ''
expect_fail 'positive integer' push refs/tags/v0.2.0 "$repo" 0 ''
expect_fail 'versionName' workflow_dispatch refs/heads/main "$repo" 4 'bad name'
expect_fail 'versionName' push refs/tags/v0.2.0/extra "$repo" 4 ''
expect_fail '50 characters' workflow_dispatch refs/heads/main "$repo" 4 \
  '123456789012345678901234567890123456789012345678901'

python3 - "$workflow" <<'PY'
import sys
from pathlib import Path

text = Path(sys.argv[1]).read_text()
required = [
    "workflow_dispatch:",
    "pull_request:",
    "r0adkll/upload-google-play@v1",
    "tracks: internal",
    "status: completed",
    "PLAY_SERVICE_ACCOUNT_JSON",
    "mappingFile:",
    "debugSymbols:",
    "assembleDebug testDebugUnitTest",
    "bundleRelease",
    "HECHURA_UPLOAD_KEYSTORE_BASE64",
]
missing = [item for item in required if item not in text]
if missing:
    raise SystemExit("workflow is missing: " + ", ".join(missing))
if "tracks: production" in text or "\n    track:" in text:
    raise SystemExit("publish must set tracks: internal and not the deprecated track input")
# A bare `on.push` (no tag filter) keeps check/release on ordinary pushes.
if "on:\n  push:\n  pull_request:" not in text:
    raise SystemExit("push and pull_request must stay unfiltered so check and release still run")
PY

echo "resolve-play-version: ok"
