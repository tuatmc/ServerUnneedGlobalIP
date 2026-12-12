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
mise run test
```

- `<runtime:version>` はディレクトリ名と同じ綴りで指定する (例: `mise run client Fabric:26.3`)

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

- Fabric版はFabric APIが必要

## CI/CD

- GitHub ActionsでCI/CDを行う
- リンターも行う
- ビルドはGitHub Actionsで行う
  - Release にビルド済みのjarをアップロードする
- Modのランタイムの新しいバージョンがでたらrenovateでPRを作る
  - ビルドが通らなければそのrenovateが作ってきたPRのブランチで作業する

## 実装方針

### 名前空間

- `dev.sugawa`

### ModID

- `serverunneedglobalip`

### Config

- 項目の一覧とデフォルトの値は [howtowork.md](howtowork.md#config) を参照
- coreはConfigのファイルを読み込まない
  - coreにConfig管理クラスがあり,各ランタイムのコードがConfigプロバイダーを渡す
  - coreはConfigプロバイダーを通して値を取得する
- Forge,NeoForge
  - それぞれの標準のConfig機能でConfigプロバイダーを実装する
- Fabric
  - 標準のConfig機能がないので,Configプロバイダーを独自実装する
  - Forge系と同じディレクトリにある,同じ名前で同じ形式のtomlファイルを読み込む
  - tomlライブラリをFabric版のjarに組み込む

| 種類 | ファイル名 | 場所 |
| --- | --- | --- |
| `CLIENT` | `<modid>-client.toml` | `config` |
| `COMMON` | `<modid>-common.toml` | `config` |
| `SERVER` | `<modid>-server.toml` | NeoForgeは`config` (ワールドの`serverconfig`にあればそちらを優先).Forgeはワールドの`serverconfig`.FabricはNeoForgeに合わせて`config` |
