# 開発

## 開発環境

- miseで整える
  - Windowsでも実行できるように `run_windows` を使う

```
mise install
mise run setup
mise run client <runtime:version>
mise run server <runtime:version>
mise run format
mise run build
```

## ディレクトリ

- coreプログラムとそれぞれのランタイムのディレクトリがあって,各ランタイムのディレクトリに各バージョンがある

```
.
├── docs
├── build
├── core
├── Fabric
├── Forge
└── NeoForge
```

## 対応バージョン

| ランタイム | 対応バージョン | 対応 |
| --- | --- | --- |
| Fabric | 26.3 | 予定 |
| .. | 26.2 | 予定 |
| .. | 26.1.2 | 予定 |
| .. | 1.21.1 | 予定 |
| Forge | 26.3 | 予定 |
| .. | 26.2 | 予定 |
| .. | 26.1.2 | 予定 |
| .. | 1.21.1 | 予定 |
| NeoForge | 26.3 | 予定 |
| .. | 26.2 | 予定 |
| .. | 26.1.2 | 予定 |
| .. | 1.21.1 | 予定 |

## CI/CD

- GitHub ActionsでCI/CDを行う
- リンターも行う
- ビルドはGitHub Actionsで行う
  - Release にビルド済みのjarをアップロードする
- Modのランタイムの新しいバージョンがでたらrenovateでPRを作る
  - ビルドが通らなければそのrenovateが作ってきたPRのブランチで作業する
