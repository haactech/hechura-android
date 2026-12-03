#!/usr/bin/env bash
# Writes a native-debug-symbols.zip for the Play deobfuscation upload.
# Usage: collect-native-debug-symbols.sh <module-build-dir> <dest-zip>
#
# An app bundle does not get app/build/outputs/native-debug-symbols/.../native-debug-symbols.zip.
# AGP leaves the symbol tables at
# intermediates/native_symbol_tables/release/extractReleaseNativeSymbolTables/out/<abi>/*.sym
# and also copies them into the AAB under BUNDLE-METADATA/.../debugsymbols.
# This script prefers a ready-made zip, and otherwise zips that <abi> tree so
# the archive root is arm64-v8a/, armeabi-v7a/, and the other ABIs.

set -euo pipefail

build_dir=${1:?module build dir}
dest=${2:?destination zip}
symbol_root="$build_dir/intermediates/native_symbol_tables/release/extractReleaseNativeSymbolTables/out"

if [[ ! -d "$build_dir" ]]; then
  echo "Build directory does not exist: $build_dir" >&2
  exit 1
fi

mkdir -p "$(dirname "$dest")"
dest=$(cd "$(dirname "$dest")" && pwd)/$(basename "$dest")

copy_zip() {
  local src=$1
  if ! unzip -t "$src" >/dev/null; then
    echo "native-debug-symbols.zip is not a valid zip: $src" >&2
    exit 1
  fi
  if ! unzip -Z1 "$src" | grep -q .; then
    echo "native-debug-symbols.zip is empty: $src" >&2
    exit 1
  fi
  cp "$src" "$dest"
  printf 'Collected native debug symbols from %s\n' "$src"
}

primary="$build_dir/outputs/native-debug-symbols/release/native-debug-symbols.zip"
if [[ -f "$primary" ]]; then
  copy_zip "$primary"
  exit 0
fi

found=$(find "$build_dir" -type f -name 'native-debug-symbols.zip' -print | head -n 1 || true)
if [[ -n "$found" && -f "$found" ]]; then
  copy_zip "$found"
  exit 0
fi

if [[ -d "$symbol_root" ]]; then
  mapfile -t symbol_files < <(find "$symbol_root" -type f -print | sort)
  if [[ ${#symbol_files[@]} -gt 0 ]]; then
    list=$(mktemp)
    for file in "${symbol_files[@]}"; do
      printf '%s\n' "${file#"$symbol_root"/}"
    done >"$list"
    (
      cd "$symbol_root"
      zip -q -@ "$dest" <"$list"
    )
    rm -f "$list"
    if ! unzip -t "$dest" >/dev/null; then
      echo "Failed to zip native symbol tables from $symbol_root" >&2
      exit 1
    fi
    printf 'Collected native debug symbols from %s\n' "$symbol_root"
    exit 0
  fi
fi

echo "AGP did not produce native debug symbols under $build_dir." >&2
echo "A Play publish sets HECHURA_NATIVE_DEBUG_SYMBOLS=true and installs the NDK from hechuraNdkVersion so release ndk.debugSymbolLevel SYMBOL_TABLE can extract .sym files." >&2
exit 1
