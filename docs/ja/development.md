# 開発

## 開発環境

- [mise](https://mise.jdx.dev/getting-started.html) で整える
  - macOS,Linux: `curl -fsSL https://mise.run | sh`
  - Windows (PowerShell): `irm https://mise.run/powershell | iex`
  - Windowsでも実行できるように `run_windows` を使う

```
mise install
mise run setup
mise run client <runtime:version>
mise run server <runtime:version>
mise run format
mise run build [runtime:version]
mise run test
```

- `mise install`は`mise.toml`のツールを入れ,`mise run setup`は開発に必要なセットアップを行う
- `<runtime:version>` はディレクトリ名と同じ綴りで指定する (例: `mise run client Fabric:26.3`)
- `mise run build`は,指定がなければすべてをビルドする
  - 指定するとそのバージョンだけをビルドし,整形と検査はしない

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

- ソースは共有し,各バージョンのモジュールが自分のMinecraftでコンパイルする

| ディレクトリ | 置くもの |
| --- | --- |
| `core/src/main` | Minecraftに触れないコード |
| `core/src/minecraft`, `core/src/minecraftClient` | Minecraftに触れ,ランタイムに触れないコードとリソース.`minecraftClient`はクライアント用 |
| `core/src/minecraftClient-<バージョン>` | 上のうち,Minecraftのバージョンで違うコード.どのバージョンにも同じクラス名で置く |
| `<ランタイム>/src` | バージョンで変わらない,ランタイムに触れるコードとリソース.`client`はクライアント用 |
| `<ランタイム>/<バージョン>/src` | バージョンで違う,ランタイムに触れるコード |

- バージョンで違うコードは小さいクラスに分け,中身が同じバージョンがあってもそれぞれに置く
  - mixinは,引数の型や数が違うものだけを各バージョンに置く
- 上の共有のディレクトリの読み込みなど,ランタイムに共通のビルドの設定は`gradle/mod.gradle.kts`に置く
- 共有するコードはJava 21の構文で書く
- 共有するコードのテストは`Fabric/src/test`に置き,重複して実行しないように最新のFabricのモジュールだけで実行する
- 整形と検査は,`core`とランタイムのモジュールで1回だけ行う.バージョンのディレクトリのファイルはランタイムのモジュールで行う
- Minecraft,Fabric API,Fabric Loader,Forge,NeoForgeのバージョンは,`gradle/libs.versions.toml`にMinecraftごとに書く
  - ビルドに使うMinecraftは`<ランタイム>-minecraft-mc<バージョン>`で,ランタイムごとに上げる.NeoForgeでは,NeoForgeのバージョンで決まる
- ビルドには最新のローダーを使う.利用者に求める最低のバージョンは`<ランタイム>-min-mc<バージョン>`に別に書き,Modの情報にはこちらを入れる
  - 最低のバージョンは,動くと確かめた最も古いもの (ベータを除く) にし,互換性が切れたときだけ手で上げる
  - 正式リリース (Forgeでは推奨バージョン) がまだ無いMinecraftでは,動くと確かめたベータを入れ,出たら見直す

## 対応バージョン

| ランタイム | 対応バージョン | 対応 |
| --- | --- | --- |
| Fabric | 26.4 | 済み |
| .. | 26.3 | 済み |
| .. | 26.2 | 済み |
| .. | 26.1.2 | 済み |
| .. | 1.21.1 | 済み |
| Forge | 26.4 | 済み |
| .. | 26.3 | 済み |
| .. | 26.2 | 済み |
| .. | 26.1.2 | 済み |
| .. | 1.21.1 | 済み |
| NeoForge | 26.4 | 済み |
| .. | 26.3 | 済み |
| .. | 26.2 | 済み |
| .. | 26.1.2 | 済み |
| .. | 1.21.1 | 済み |

- FabricではFabric APIが必要

## 新しいMinecraftのバージョンの追加

- 新しい正式リリースに対応するローダー (ベータを含む) が出ると,GitHub Actions (`.github/workflows/new-minecraft.yml`) が,そのローダーだけのPRを`minecraft/<ランタイム>/<バージョン>`のブランチから`dev`へ出す
  - 6時間ごとに調べる.手動でも動かせる.スナップショットと,スナップショット用のローダーは対象にしない
  - 整形と検査,coreのテスト,そのjarのビルドが成功すると,自動で`dev`にマージし,「実機で確かめる」というIssueを作る.失敗すると,下書きのPRが残る
  - その間に`dev`が進んでも,競合しなければビルドし直さずにマージする.`main`へのPRで全てをビルドするため
  - 宛先が`dev`でなくなったPRと,コミットが増えたPRはマージしない
- モジュールが無い系列 (26.5など) では,雛形を足す
  - 雛形は,そのランタイムの最新のモジュールをコピーし,ローダーのバージョンなどを書き換えただけのもの
  - モジュールの名前は,同じ系列のモジュールが他のランタイムにあれば,それに合わせる
  - どのランタイムにも無い系列では,開いているPRがある間は他のランタイムのPRを出さない.共有するコードを先に直すため
  - そのランタイムと系列のPR (閉じたものも含む) があれば何もしない
- モジュールがある系列の修正リリース (26.4.1など) では,モジュールを増やさず,`gradle/libs.versions.toml`のビルドに使うMinecraftとローダーを上げる
  - モジュールの名前 (26.4) と最低のバージョンは変えず,1つのjarで26.4と26.4.1の両方に対応する
  - そのランタイムと修正リリースのPR (閉じたものも含む) があれば何もしない.1.21.xは対象外
- PRが下書きのまま残ったら,PRの「CI」から失敗した実行を開く
  - 通信などの一時的な失敗なら,「Re-run failed jobs」を押すと,マージまで進む
  - それ以外は,PRのブランチで直してpushする.全てのjarのCIが動くので,通ったら実機で確かめ,普通のPRとしてレビューしてマージする
- 「実機で確かめる」Issueが開いている間は,`dev`を`main`にマージしない.Issueでは次を行う
  1. 起動,サーバ一覧の表示,参加を確かめる.修正リリースでは,モジュールの名前のバージョンでも確かめる
  2. 雛形では,最低のバージョンを決める.ビルドと同じバージョンが入っているので,より古いものでも動くと確かめたら,`usage.md`の表と一緒に下げる
- 修正リリースで1つのjarで両立しなければ,次のどれかにする
  - 違う部分を,実行時にバージョンで選ぶ
  - モジュールの名前を26.4.1に変え,26.4への対応をやめる
  - 26.4.1のモジュールを足し,26.4の対応範囲をその前までに狭める.次の修正リリースでは,系列で最新のモジュールだけを上げる
- 手元でも,検知と書き換えができる.Python 3.11以上が要る

```
./scripts/minecraft/detect.py
./scripts/minecraft/update.py Fabric 26.5
./scripts/minecraft/update.py NeoForge 26.4.1
```

## CI/CD

- GitHub ActionsでCI/CDを行う.miseは使わない
- ブランチ
  - `main`: リリースするもの
  - `dev`: 開発中のもの
  - 作業ブランチ: `dev`から作り,`dev`にPRを出す
- `dev`から`main`へのPRはmerge commitでマージする.squashは使わない.マージした後も`dev`は消さない
  - このPRを開いた後に新しいMinecraftの自動のマージがあると,最新のコミットのCIは承認を待つ.PRの「Approve workflows to run」を押すと動く
  - Issueを閉じる`Closes`はこのPRに書く.`dev`へのPRに書いても閉じない
  - このPRはマージする直前に出す.開いている間は,RenovateのPRなどが`dev`に入るたびに全てのビルドが走る
- PRを出す前に,手元で`mise run build`を通す.`dev`へのPRではビルドとテストを行わないため
- PRの確認 (`.github/workflows/ci.yml`)

| PR | 内容 |
| --- | --- |
| `dev`へのPR | 整形と検査だけ |
| `main`へのPR | 全てのビルドとテスト.整形と検査も含む |
| `minecraft/`で始まるブランチのPR | `dev`へのPRでも,`main`へのPRと同じ |
| `renovate/`で始まるブランチのPR | 上と同じ.ただし`dev`へのPRで,変更が`gradle/libs.versions.toml`だけなら,ビルドはそのランタイムの全てのバージョンだけ |

- 全てのビルド (`.github/workflows/build.yml`)
  - jarごとに別のjobで並列に行う.jobの一覧は`<ランタイム>/<バージョン>`のディレクトリから作るので,バージョンを足してもworkflowは直さない
  - 1つが失敗しても他は最後まで動く.失敗したjarは`Forge:26.3`のようなjobの名前で分かる
  - coreのテストは別のjobで1回だけ行う.手元では`mise run build <runtime:version>`で同じjarを作れる
- キャッシュ
  - どのjobも使うGradleのプラグインなどは,1つを共有する
  - Forgeは準備 (逆コンパイルなど) に1つ4分から8分かかるので,結果をjarごとに保存する.Forgeのバージョンを上げると,前のバージョンの結果を読んで差分だけを準備する
    - `renovate/`のPRでは読むだけで,保存しない.PRの結果は他から読めず,たまると10GBの枠から`main`の分が消えるため
  - FabricとNeoForgeは準備が1分ほどで済むので保存しない
  - 全てのビルドは,キャッシュがあれば約2分,Forgeのバージョンを上げたときは3分から4分,無ければ約9分かかる
- Release (`.github/workflows/release.yml`)
  - `main`にマージすると全てをビルドする.`gradle.properties`の`version`のReleaseが無ければ,タグ`v<version>`とReleaseを作り,jarを載せて公開する.jarが1つでも欠けたら公開しない
  - そのバージョンが公開済みなら,Releaseのjarをビルドしたものに入れ替える.新しいjarを全て載せてから,ビルドに無いjarを消す.タグは動かさない
    - 同じ名前で中身が違うjarは,入れ替えずに警告を出す.`version`の上げ忘れか,ビルドに使うツールの更新か,Fabricでの修正リリースへの更新で出る
  - `version`は,Modのコードが変わったときだけ,`dev`から`main`へのPRを出す前に上げる.ローダーの更新やMinecraftの追加では上げない
  - jarの名前は`serverunneedglobalip-<version>-<ローダー>-<Minecraft>-<ローダーのバージョン>.jar`.ローダーのバージョンはビルドに使ったもので,FabricではFabric Loaderのもの
  - リポジトリの変数`RELEASE_ENABLED`が`true`のときだけ公開する.それ以外はビルドだけを行う
  - 失敗したときや,変数を設定した後に公開するときは,Actionsの画面でReleaseを選び,`main`で`Run workflow`を押す.残った下書きや入れ替えは続きから行う
  - `main`の最新のコミットでなければ公開しない.古い実行をやり直して,古いjarに戻るのを防ぐため
  - 新しく作るときは,同じバージョンのタグが別のコミットにあると失敗する.タグを消すか,バージョンを上げる
  - GitHubのimmutable releasesは有効にしない.公開した後にjarを入れ替えられなくなる
- Modのランタイムの新しいバージョンがでたらrenovateでPRを作る
  - ランタイムごとに1本,`dev`に出る.ビルドに使うバージョンだけを上げる
  - CIが全て成功したPRは,Renovateが次に動いたときに`dev`へ自動でマージする (約4時間後.1回に2本まで).`main`へは自動でマージしない
    - CIが失敗したとき,終わっていないとき,結果が無いときはマージしない
    - 止めたいPRには`stop-updating`のラベルを付ける.閉じるだけでは作り直され,マージされる
  - 新しいバージョンは約4時間ごとに調べる.RenovateのPRを1つもマージしていない間は1日1回
  - 今のモジュールのMinecraft用のものだけを提案する.スナップショット用のものは提案しない
  - NeoForgeのベータは,ベータを使っているMinecraftにだけ提案する.正式リリースが出れば,それを提案する
  - マージする前に次のバージョンが出ると,同じPRが更新される
  - ビルドが通らなければそのPRのブランチで直す.手でコミットした後は,RenovateはそのPRを更新もマージもしないので,手でマージする
  - 設定は`main`の`renovate.json`が使われる.止めるときは`"enabled": false`を足して`main`に入れ,残ったPRを閉じる

## ライセンス

- 本体は MIT License ([LICENSE](../../LICENSE)). 全てのjarの直下に同梱する
- Fabric用のjarが同梱 (Jar-in-Jar) する night-config は LGPL-3.0. 全てのFabric用のjarの `licenses/night-config/` にLGPL-3.0とGPL-3.0の全文と告知を同梱する (元は `Fabric/licenses/night-config/`)
- 全てのjarが同梱 (Jar-in-Jar) する jsch はBSDライセンス. 中に含む JZlib もBSD,jBCrypt はISC. 全てのjarの `licenses/jsch/` に全文と告知を同梱する (元は `licenses/jsch/`)

## 実装方針

### 名前空間

- `dev.sugawa`

### ModID

- `serverunneedglobalip`

### 文言

- ログ (infoからdebugまで全て) と例外の文言は英語で書く.画面の文は `lang/` にMinecraftの言語ごとに書く
  - 設定ファイルのコメントとModの説明は日本語で書く

### Config

- 項目の一覧とデフォルトの値は [howtowork.md](howtowork.md#config) を参照
- coreはConfigのファイルを読み込まない
  - coreにConfig管理クラスがあり,各ランタイムのコードがConfigプロバイダーを渡す
  - coreはConfigプロバイダーを通して値を取得する
- Forge,NeoForge
  - それぞれの標準のConfig機能でConfigプロバイダーを実装する
  - NeoForgeでは,サーバの設定をプレイヤーに送らないように,サーバ用の種類 (`SERVER`.26.3以降では`SYNCED`) を使わない
  - NeoForgeでは,tomlとして読めないファイルと動作中に編集されたファイルを標準の機能に作り直させず,起動時に読んだ値を使い続ける
  - NeoForgeでは,欠けた項目などを補うときに,未知の項目と利用者が書いたコメントは消える.元のファイルは`.bak`に残る
  - Forgeでは,標準のConfigの定義 (`ForgeConfigSpec`) でファイルを1回だけ読み,Forgeの管理には登録しない
    - 登録すると,動作中の編集で読み直されて書き換わり,停止時にも書き戻される.参加先のサーバにも値を変えられる
    - 欠けた項目などを補う動作はNeoForgeと同じで,元のファイルは`.bak`に残る
- Fabric
  - 標準のConfig機能がないので,Configプロバイダーを独自実装する
  - Forge系と同じディレクトリにある,同じ名前で同じ形式のtomlファイルを読み込む
  - tomlライブラリをFabric用のjarに組み込む
- coreが値を書くのは,自動で作ったか既定の場所にある鍵のパスを`KEY`に書くときだけ
  - 書けなければ警告して続ける.次の起動では既定の場所の同じ鍵を使う
  - 相対パスの基準は,ランタイムが渡すゲームディレクトリ
- coreが項目の値を書くときは,どのランタイムでもNight Configでファイルを読み直し,その項目だけを変えて書く
- 欠けた項目を補うときと値を書くときは,権限を変えないよう,置き換えずに上書きする.書式はNight Configが整える
  - NeoForgeの標準は置き換えて書くので,登録の前に`ModConfigSpec`で直して書き,標準には直させない
  - `.bak`はForge系の標準と同じ名前で作る.NeoForgeの標準のバックアップは,Modが先に補うと動かず,privateで呼べないので自前で作る.Fabricは作らない
- どのランタイムでも,tomlとして読めないファイルは書き換えない
  - サーバは,理由と対処を表示してServerUnneedGlobalIPを始めない.Minecraftは動き続ける
  - クライアントは,エラーをログに出してデフォルトの値を使う

| 種類 | ファイル名 | 場所 |
| --- | --- | --- |
| `CLIENT` | `<modid>-client.toml` | `config` |
| `COMMON` | `<modid>-common.toml` | `config` |
| `SERVER` | `<modid>-server.toml` | `config` |
