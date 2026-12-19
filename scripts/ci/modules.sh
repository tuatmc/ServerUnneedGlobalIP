#!/usr/bin/env bash
# baseからheadへの変更が, gradle/libs.versions.tomlのMinecraftごとの行 (-mc<数字>) だけなら,
# ビルドするモジュール (例: NeoForge/26.4) を空白区切りで出す. それ以外は何も出さない (全てをビルドする).
# 使い方: modules.sh <base> <head>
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
    # -mcの後の数字は, バージョンのディレクトリ名から点を除いたもの (26.1.2なら2612)
    module=$(git ls-tree -r --name-only "$head" -- "$runtime" |
        sed -n "s|^\($runtime/[^/]*\)/build\.gradle\.kts$|\1|p" |
        while IFS= read -r dir; do
            version=${dir#*/}
            # [ ] && echo にすると, 最後のディレクトリが違うときにset -eで終わる
            if [ "${version//./}" = "$digits" ]; then echo "$dir"; fi
        done)
    # モジュールが無い行 (消したバージョンなど) は, 絞らずに全てをビルドする
    [ -n "$module" ] || exit 0
    modules+=("$module")
done < <(git diff -U0 "$base" "$head" -- "$toml" | grep -E '^[-+][^-+]')

printf '%s\n' "${modules[@]}" | sort -u | paste -sd ' '
