#!/usr/bin/env bash
# その系列の版のブランチかPR (閉じたものも含む) があるかを出す. 使い方: find-proposal.sh 26.4
set -euo pipefail

series=$1

branches=$(gh api --paginate "repos/{owner}/{repo}/git/matching-refs/heads/minecraft/" \
    --jq '.[].ref | ltrimstr("refs/heads/")')
pull_requests=$(gh pr list --state all --limit 1000 --json headRefName --jq '.[].headRefName')

if grep -Eqx "minecraft/${series//./\\.}(\.[0-9]+)?" <<<"$branches"$'\n'"$pull_requests"; then
    echo "proposed=true"
else
    echo "proposed=false"
fi
