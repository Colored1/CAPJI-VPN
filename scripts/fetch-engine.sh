#!/usr/bin/env bash
# Fetches the OpenVPN engine (ics-openvpn) at a pinned commit, including its native submodules,
# into third_party/ics-openvpn. CI runs this script; run it once locally before building.
set -euo pipefail

ENGINE_REPO="https://github.com/schwabe/ics-openvpn.git"
ENGINE_COMMIT="406ca60e28a6a927064539c32f97a0b6839f8d3f"

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST="$ROOT/third_party/ics-openvpn"

if [ -f "$DEST/main/src/main/cpp/CMakeLists.txt" ] && \
   [ "$(git -C "$DEST" rev-parse HEAD 2>/dev/null || true)" = "$ENGINE_COMMIT" ]; then
  echo "Engine already present at $ENGINE_COMMIT"
  exit 0
fi

rm -rf "$DEST"
mkdir -p "$DEST"
git -C "$DEST" init -q
git -C "$DEST" remote add origin "$ENGINE_REPO"
git -C "$DEST" fetch --depth 1 origin "$ENGINE_COMMIT"
git -C "$DEST" checkout -q FETCH_HEAD
git -C "$DEST" submodule update --init --recursive --depth 1 --jobs 4
echo "Engine ready: $(git -C "$DEST" rev-parse HEAD)"
