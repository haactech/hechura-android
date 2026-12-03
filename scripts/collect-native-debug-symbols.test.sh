#!/usr/bin/env bash

set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
script="$root/scripts/collect-native-debug-symbols.sh"

fail() {
  echo "FAIL: $*" >&2
  exit 1
}

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

mkdir -p "$tmp/build/outputs/native-debug-symbols/release"
symbol_dir=$(mktemp -d)
trap 'rm -rf "$tmp" "$symbol_dir"' EXIT
mkdir -p "$symbol_dir/arm64-v8a"
echo 'symbol' >"$symbol_dir/arm64-v8a/libxeno_native.so"
(
  cd "$symbol_dir"
  zip -q "$tmp/build/outputs/native-debug-symbols/release/native-debug-symbols.zip" arm64-v8a/libxeno_native.so
)

bash "$script" "$tmp/build" "$tmp/out/native-debug-symbols.zip"
[[ -f "$tmp/out/native-debug-symbols.zip" ]] || fail "did not copy the standard zip"
unzip -Z1 "$tmp/out/native-debug-symbols.zip" | grep -q 'arm64-v8a/libxeno_native.so' || fail "zip contents"

rm -rf "$tmp/build/outputs"
mkdir -p "$tmp/build/intermediates/nested"
cp "$tmp/out/native-debug-symbols.zip" "$tmp/build/intermediates/nested/native-debug-symbols.zip"
rm -f "$tmp/fallback.zip"
bash "$script" "$tmp/build" "$tmp/fallback.zip"
[[ -f "$tmp/fallback.zip" ]] || fail "did not find a nested zip"

rm -rf "$tmp/build"
mkdir -p "$tmp/build/intermediates/native_symbol_tables/release/extractReleaseNativeSymbolTables/out/arm64-v8a"
echo 'sym' >"$tmp/build/intermediates/native_symbol_tables/release/extractReleaseNativeSymbolTables/out/arm64-v8a/libxeno_native.so.sym"
rm -f "$tmp/from-syms.zip"
bash "$script" "$tmp/build" "$tmp/from-syms.zip"
unzip -Z1 "$tmp/from-syms.zip" | grep -qx 'arm64-v8a/libxeno_native.so.sym' || fail "symbol table zip layout: $(unzip -Z1 "$tmp/from-syms.zip")"

if bash "$script" "$tmp/missing" "$tmp/nope.zip" >/tmp/collect-symbols-err.txt 2>&1; then
  fail "missing build dir should fail"
fi

echo "collect-native-debug-symbols: ok"
