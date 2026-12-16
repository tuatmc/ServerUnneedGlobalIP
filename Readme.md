# ServerUnneedGlobalIP

グローバルIP不要なMinecraftサーバを構築するためのMod

## 使い方

1. サーバと参加するプレイヤーの `mods` フォルダにModを入れる
2. サーバを起動し,コンソールの `Server address` に出たアドレスをプレイヤーに伝える
3. プレイヤーは,そのアドレスをサーバ一覧に追加して参加する

詳しくは [docs/ja/usage.md](docs/ja/usage.md) を参照する.

### 利用条件

標準のSRV_USモードは,起動すると第三者のサービス [srv.us](https://srv.us) に自動でつなぐ.次のことを理解し,同意できるときだけ使う.

- サーバのグローバルIPは,サーバアドレスを知っている人とsrv.usの運営者に公開される
- プレイヤーのグローバルIPは,サーバとsrv.usの運営者に公開される
- srv.usは,[公式ページ](https://srv.us) の記載に従って使う

srv.usを使わないときは,HTTPモードで,Cloudflare Tunnelやngrokなどのトンネルを自分で用意する.トンネルは,各サービスの利用規約に同意したうえで使う.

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

## ライセンス

- 本体は MIT License で,[LICENSE](LICENSE) を参照する
- jarに同封するライブラリは,それぞれのライセンスに従う
  - jsch (BSD系): 全文は [licenses/jsch/](licenses/jsch/) を参照する
  - night-config (LGPL-3.0,Fabric版だけが同封する): 全文は [Fabric/licenses/night-config/](Fabric/licenses/night-config/) を参照する
- jarの直下に本体の `LICENSE` が,`licenses/` にライブラリの全文が入っている
