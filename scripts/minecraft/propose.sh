#!/usr/bin/env bash
# minecraft/<ランタイム>/<バージョン> のブランチからdevへ下書きのPRを出し, CIに渡すものを `名前=値` の行で出す.
# 使い方: propose.sh Fabric 26.5
set -euo pipefail

runtime=$1
version=$2
branch=test155b/$runtime/$version
title="[確認用] ${runtime}の${version}に対応する"
repository=$GITHUB_SERVER_URL/$GITHUB_REPOSITORY

cd "$(dirname "$0")/../.."
updated=$(./scripts/minecraft/update.py "$runtime" "$version")
{
    git switch -c "$branch"
    git add -A
    git commit -m "$title"
    git push origin "$branch"
} >&2

# ブランチだけが残ると, 次の実行でpushできない
url=$(gh pr create --draft --base test/issue-155-base --head "$branch" --title "$title" --body "${updated#*$'\n'}

[CI]($repository/actions/runs/$GITHUB_RUN_ID)が成功すると, 自動で\`dev\`にマージし, 実機で確かめるためのIssueを作る.

CIが終わってもこのPRが開いていれば, 失敗している. [手順]($repository/blob/dev/docs/ja/development.md#新しいminecraftのバージョンの追加)のとおりに, このブランチで直す.") ||
    { git push origin --delete "$branch" >&2; exit 1; }

echo "module=${updated%%$'\n'*}"
echo "commit=$(git rev-parse HEAD)"
echo "pull-request=$url"
