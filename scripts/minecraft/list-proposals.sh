#!/usr/bin/env bash
# minecraft/<バージョン> のブランチかPR (閉じたものも含む) があるバージョンを出す.
set -euo pipefail

gh api --paginate "repos/{owner}/{repo}/git/matching-refs/heads/minecraft/" \
    --jq '.[].ref | ltrimstr("refs/heads/minecraft/")'
gh pr list --state all --limit 1000 --json headRefName \
    --jq '.[].headRefName | select(startswith("minecraft/")) | ltrimstr("minecraft/")'
