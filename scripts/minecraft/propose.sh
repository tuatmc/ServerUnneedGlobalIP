#!/usr/bin/env bash
# 雛形を作り, minecraft/<バージョン> のブランチからdevへの下書きのPRを出す. 使い方: propose.sh 26.4
set -euo pipefail

version=$1
branch=minecraft/$version
series=$(cut -d. -f1,2 <<<"$version")

find_issue() {
    gh issue list --limit 1000 --json number,title \
        --jq ".[] | select(.title == \"Minecraft ${series}に対応する\") | \"対応: #\(.number)\""
}

push_scaffold() {
    git switch -c "$branch"
    git add -A
    git commit -m "Minecraft ${version}の雛形を足す"
    git push origin "$branch"
}

describe() {
    cat <<BODY
Minecraft ${version}のモジュールの雛形を足す. 一つ前のバージョンをコピーしただけで, 移植はまだ. $1

$2

このブランチで行うこと

- [ ] コンパイルエラーを直し, 全てのビルドを通す
- [ ] 3つのローダーで, 起動, サーバ一覧の表示, 参加を実機で確かめる
- [ ] Forgeの推奨バージョンとNeoForgeの正式リリースに上げる. 出るまでマージしない
- [ ] 最低のバージョン (\`*-min-mc${version//./}\`) と使い方の表を, 動くと確かめたバージョンにする

CIは, このブランチにpushするか, 「Approve workflows to run」を押すと動く.
BODY
}

cd "$(dirname "$0")/../.."
issue=$(find_issue)
loaders=$(./scripts/minecraft/scaffold.py "$version")
body=$(describe "$issue" "$loaders")
push_scaffold

# ブランチだけが残ると, 次の実行でPRがあるとみなしてしまう
gh pr create --draft --base dev --head "$branch" --title "Minecraft ${version}に対応する" --body "$body" ||
    { git push origin --delete "$branch"; exit 1; }
