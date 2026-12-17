#!/usr/bin/env bash
# 対応するローダーが揃わないことをIssueにする. 同じ系列のIssueがあれば何もしない.
# 使い方: report-delay.sh 26.4 "Forge, NeoForge"
set -euo pipefail

title="Minecraft $1に対応する"

titles=$(gh issue list --state all --limit 1000 --json title --jq '.[].title')
if grep -Fqx "$title" <<<"$titles"; then
    exit
fi

gh issue create --title "$title" --body "公開から14日たっても, 対応するローダーが揃わない. 無いもの: $2

揃えば, 自動でPRが出る. 待たずに進めるかを決める."
