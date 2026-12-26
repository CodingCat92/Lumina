#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
g++ -std=c++17 -O3 scripts/motion/guardians.cpp -o "$work/render" -l:libwebp.so.7
for stage in 1 2 3; do
    for species in 0 1 2 3 4; do
        "$work/render" "$species" "$stage" app/src/main/res/drawable-nodpi
    done
done
