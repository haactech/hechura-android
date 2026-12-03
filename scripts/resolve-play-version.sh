#!/usr/bin/env bash
# Decides whether this GitHub Actions run publishes to the Play internal
# track, and which versionCode / versionName the release bundle should use.
#
# Local builds and ordinary CI do not use this script. Gradle then keeps
# versionCode 1 and versionName 0.1.0.
#
# A publish uses versionCode = GITHUB_RUN_NUMBER + 1. run_number starts at 1
# and increases on every run of .github/workflows/android.yml, including
# pushes and pull requests that do not publish. The + 1 keeps the code above
# the versionCode 1 already on the internal track (the smallest result is 2).
# Re-running the same workflow run reuses the code. A new run gets a new one.
#
# versionName:
#   tag v0.2.0              -> 0.2.0
#   workflow_dispatch input -> that input
#   workflow_dispatch empty -> 0.1.<versionCode>
#
# Environment:
#   GITHUB_EVENT_NAME            push | pull_request | workflow_dispatch | ...
#   GITHUB_REF                   refs/heads/... | refs/tags/v0.2.0 | refs/pull/...
#   GITHUB_REPOSITORY            must be haactech/hechura-android to publish
#   GITHUB_RUN_NUMBER            positive integer; required only when publishing
#   HECHURA_VERSION_NAME_INPUT   optional workflow_dispatch version_name
#
# Stdout is KEY=VALUE lines: publish, and when publishing, version_code and
# version_name. A run that must not publish prints publish=false and exits 0.

set -euo pipefail

event=${GITHUB_EVENT_NAME:-}
ref=${GITHUB_REF:-}
repo=${GITHUB_REPOSITORY:-}
run_number=${GITHUB_RUN_NUMBER:-}

publish=false
if [[ "$repo" == "haactech/hechura-android" && "$event" == "workflow_dispatch" ]]; then
  publish=true
elif [[ "$repo" == "haactech/hechura-android" && "$event" == "push" && "$ref" == refs/tags/v[0-9]* ]]; then
  publish=true
fi

if [[ "$publish" != true ]]; then
  printf 'publish=false\n'
  exit 0
fi

if [[ ! "$run_number" =~ ^[1-9][0-9]*$ ]]; then
  echo "GITHUB_RUN_NUMBER must be a positive integer to publish, got '${run_number}'." >&2
  exit 1
fi

version_code=$((run_number + 1))
# run_number >= 1, so version_code >= 2. Kept so a later edit cannot ship 1.
if [[ "$version_code" -le 1 ]]; then
  echo "versionCode must be greater than 1 (versionCode 1 is already on the internal track)." >&2
  exit 1
fi

trim() {
  local s=$1
  s=${s#"${s%%[![:space:]]*}"}
  s=${s%"${s##*[![:space:]]}"}
  printf '%s' "$s"
}

input_name=$(trim "${HECHURA_VERSION_NAME_INPUT:-}")
if [[ "$event" == "workflow_dispatch" && -n "$input_name" ]]; then
  version_name=$input_name
elif [[ "$event" == "push" && "$ref" == refs/tags/v[0-9]* ]]; then
  version_name=${ref#refs/tags/v}
else
  version_name="0.1.${version_code}"
fi

if [[ ${#version_name} -lt 1 || ${#version_name} -gt 50 ]]; then
  echo "versionName must be 1 to 50 characters, got '${version_name}'." >&2
  exit 1
fi
if [[ ! "$version_name" =~ ^[0-9A-Za-z][0-9A-Za-z.+_-]*$ ]]; then
  echo "versionName '${version_name}' must start with a letter or digit and use only letters, digits, '.', '+', '_' or '-'." >&2
  exit 1
fi

printf 'publish=true\n'
printf 'version_code=%s\n' "$version_code"
printf 'version_name=%s\n' "$version_name"
