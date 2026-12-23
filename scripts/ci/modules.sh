#!/usr/bin/env bash
# If only per-Minecraft lines (-mc<digits>) of gradle/libs.versions.toml changed from base to head,
# print the modules to build (e.g. NeoForge/26.4), separated by spaces. Otherwise print nothing (build all).
# Usage: modules.sh <base> <head>
set -euo pipefail

base=$1
head=$2
toml=gradle/libs.versions.toml

cd "$(dirname "$0")/../.."
[ "$(git diff --name-only "$base" "$head")" = "$toml" ] || exit 0

declare -A runtimes=([fabric]=Fabric [forge]=Forge [neoforge]=NeoForge)
re='^[-+](fabric|forge|neoforge)(-[a-z]+)*-mc([0-9]+) = '
modules=()
while IFS= read -r line; do
    [[ $line =~ $re ]] || exit 0
    runtime=${runtimes[${BASH_REMATCH[1]}]}
    digits=${BASH_REMATCH[3]}
    # The digits after -mc are the version directory name without dots (2612 for 26.1.2)
    module=$(git ls-tree -r --name-only "$head" -- "$runtime" |
        sed -n "s|^\($runtime/[^/]*\)/build\.gradle\.kts$|\1|p" |
        while IFS= read -r dir; do
            version=${dir#*/}
            # With [ ] && echo, set -e would exit when the last directory does not match
            if [ "${version//./}" = "$digits" ]; then echo "$dir"; fi
        done)
    # A line without a module (such as a removed version) means build all, without narrowing
    [ -n "$module" ] || exit 0
    modules+=("$module")
done < <(git diff -U0 "$base" "$head" -- "$toml" | grep -E '^[-+][^-+]')

printf '%s\n' "${modules[@]}" | sort -u | paste -sd ' '
