# ServerUnneedGlobalIP

グローバルIP不要なMinecraftサーバを構築するためのMod

## 開発環境の構築

開発は [mise](https://mise.jdx.dev/) を使って行う.

> [!NOTE]
> `mise.toml` はまだ追加されていないため,現時点では以下のコマンドは動かない.

1. miseをインストールする. 手順は[公式のGetting started](https://mise.jdx.dev/getting-started.html)を参照する.
   - macOS,Linux: `curl -fsSL https://mise.run | sh`
   - Windows (PowerShell): `irm https://mise.run/powershell | iex`
2. リポジトリのルートで以下を実行する.

```
mise install
mise run setup
```

- `mise install`: `mise.toml` に書かれたツールをインストールする
- `mise run setup`: 開発に必要なセットアップを行う

そのほかのコマンドなど,詳細は [docs/ja/development.md](docs/ja/development.md) を参照する.
