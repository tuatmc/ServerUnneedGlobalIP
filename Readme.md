# ServerUnneedGlobalIP

グローバルIP不要なMinecraftサーバを構築するためのMod

## 使い方

導入,サーバの建て方,参加の仕方,設定は [docs/ja/usage.md](docs/ja/usage.md) を参照する.

Ntfyモード (標準) を使うには,グローバルIPが公開されることを理解し,[ntfyの利用規約](https://docs.ntfy.sh/terms/)に同意する必要がある.同意できない場合はHTTPモードを使う.

## 開発環境の構築

開発は [mise](https://mise.jdx.dev/) を使って行う.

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
