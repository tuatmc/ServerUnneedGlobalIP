#!/usr/bin/env bash
# minecraft/<バージョン> のブランチからdevへの下書きのPRを出す. 使い方: propose.sh 26.4
# モジュールが無い系列なら雛形を作り, あればビルドに使うバージョンをその修正リリースに上げる.
set -euo pipefail

version=$1
branch=minecraft/$version
series=$(cut -d. -f1,2 <<<"$version")

find_module() {
    sed -nE "s/^include\(\":Fabric:(${series//./\\.}(\.[0-9]+)?)\"\)$/\1/p" settings.gradle.kts | sort -V | tail -n 1
}

find_issue() {
    gh issue list --limit 1000 --json number,title \
        --jq ".[] | select(.title == \"Minecraft ${series}に対応する\") | \"対応: #\(.number)\""
}

describe_scaffold() {
    cat <<BODY
Minecraft ${version}のモジュールの雛形を足す. 一つ前のバージョンをコピーしただけで, 移植はまだ. $1

$2

このブランチで行うこと

- [ ] コンパイルエラーを直し, 全てのビルドを通す
- [ ] 3つのローダーで, 起動, サーバ一覧の表示, 参加を実機で確かめる
- [ ] 最低のバージョン (\`*-min-mc${version//./}\`) と使い方の表を, 動くと確かめたバージョンにする
BODY
}

describe_upgrade() {
    cat <<BODY
${1}のモジュールを, Minecraft ${version}でビルドする. 同じjarで, ${1}から${version}までに対応する.

$2

このブランチで行うこと

- [ ] 全てのビルドを通す
- [ ] 3つのローダーで, このブランチのjarを使い, ${1}と${version}の両方で, 起動, サーバ一覧の表示, 参加を実機で確かめる

1つのjarで両立しなければ, 次のどれかにする

- 違う部分を, 実行時にバージョンで選ぶ
- モジュールの名前を\`${version}\`に変え, それより前への対応をやめる
- \`${version}\`のモジュールを足し, ${1}の対応範囲をその前までに狭める
BODY
}

push_changes() {
    git switch -c "$branch"
    git add -A
    git commit -m "$1"
    git push origin "$branch"
}

cd "$(dirname "$0")/../.."
module=$(find_module)
if [ -z "$module" ]; then
    issue=$(find_issue)
    loaders=$(./scripts/minecraft/scaffold.py "$version")
    body=$(describe_scaffold "$issue" "$loaders")
    push_changes "Minecraft ${version}の雛形を足す"
else
    loaders=$(./scripts/minecraft/upgrade.py "$version")
    body=$(describe_upgrade "$module" "$loaders")
    push_changes "${module}のモジュールをMinecraft ${version}でビルドする"
fi

body+="

全て済んだらマージする. ローダーの正式リリースや推奨バージョンは待たない.

CIは, このブランチにpushするか, 「Approve workflows to run」を押すと動く."

# ブランチだけが残ると, 次の実行でPRがあるとみなしてしまう
gh pr create --draft --base dev --head "$branch" --title "Minecraft ${version}に対応する" --body "$body" ||
    { git push origin --delete "$branch"; exit 1; }
