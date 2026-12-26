# 開発

[English](../en/development.md)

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
  - JDK 25でGradleを動かし,JDK 21でcoreをコンパイルする.JDK 8と17は`core/java8`のテストの実行だけに使う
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

- `core`には`core/java21`のようにJavaのバージョンごとのディレクトリがある.それぞれがコードとテストを全て持ち,互いに何も共有しない
- ソースは共有し,各バージョンのモジュールが自分のMinecraftでコンパイルする

| ディレクトリ | 置くもの |
| --- | --- |
| `core/java21/src/main` | Minecraftに触れないコード |
| `core/java21/src/minecraft`, `core/java21/src/minecraftClient` | Minecraftに触れ,ランタイムに触れないコードとリソース.`minecraftClient`はクライアント用 |
| `core/java21/src/minecraft-<バージョン>`, `core/java21/src/minecraftClient-<バージョン>` | 上のうち,Minecraftのバージョンで違うコード.どのバージョンにも同じクラス名で置く |
| `core/java8/src/main` | 同じ内容のJava 8用のコード.まだどのモジュールも使わない |
| `<ランタイム>/src` | バージョンで変わらない,ランタイムに触れるコードとリソース.`client`はクライアント用 |
| `<ランタイム>/<バージョン>/src` | バージョンで違う,ランタイムに触れるコード |

- バージョンで違うコードは小さいクラスに分け,中身が同じバージョンがあってもそれぞれに置く
  - mixinは,引数の型や数が違うものだけを各バージョンに置く
- 上の共有のディレクトリの読み込みなど,ランタイムに共通のビルドの設定は`gradle/mod.gradle.kts`に置く
- 共有するコードはJava 21の構文で書く.`core/java8`ではJava 8の構文とAPIだけを使う
  - coreのバグは`core/java21`と`core/java8`の両方で直す
- 共有するコードのテストは`Fabric/src/test`に置き,重複して実行しないように最新のFabricのモジュールだけで実行する
- `core/java8`のテストはJava 8 (`test`) とJava 17 (`testOnJava17`) で実行する.`mise run build`は両方を,`mise run test`は前者だけを実行する
- 整形と検査は,`core`とランタイムのモジュールで1回だけ行う.バージョンのディレクトリのファイルはランタイムのモジュールで行う
- Minecraft,Fabric API,Fabric Loader,Forge,NeoForgeのバージョンは,`gradle/libs.versions.toml`にMinecraftごとに書く
  - ビルドに使うMinecraftは`<ランタイム>-minecraft-mc<バージョン>`で,ランタイムごとに上げる.NeoForgeでは,NeoForgeのバージョンで決まる
- ビルドには最新のローダーを使う.利用者に求める最低のバージョンは`<ランタイム>-min-mc<バージョン>`に別に書き,Modの情報にはこちらを入れる
  - Minecraftのスナップショットには対応しない.正式リリースのMinecraft向けのローダーは,最低のバージョン以上ならベータにも対応する
  - 最低のバージョンに書く値は,ベータを除き,動くと確かめた最も古いものにし,互換性が切れたときだけ手で上げる
  - モジュールの最も古いMinecraft用に,ローダーの正式リリース (Forgeでは推奨バージョン) が無ければ,値に動くと確かめたベータを書き,出たら見直す.例: ForgeとNeoForgeの26.1

## 対応バージョン

| ランタイム | 対応バージョン | 対応 |
| --- | --- | --- |
| Fabric | 26.4 | 済み |
| .. | 26.3 | 済み |
| .. | 26.2 | 済み |
| .. | 26.1 | 済み |
| .. | 1.21.1 | 済み |
| Forge | 26.4 | 済み |
| .. | 26.3 | 済み |
| .. | 26.2 | 済み |
| .. | 26.1 | 済み |
| .. | 1.21.1 | 済み |
| NeoForge | 26.4 | 済み |
| .. | 26.3 | 済み |
| .. | 26.2 | 済み |
| .. | 26.1 | 済み |
| .. | 1.21.1 | 済み |

- FabricではFabric APIが必要

## 新しいMinecraftのバージョンの追加

- 新しい正式リリースに対応するローダーが出ると,GitHub Actions (`.github/workflows/new-minecraft.yml`) が,そのローダーだけのPRを`minecraft/<ランタイム>/<バージョン>`のブランチから`main`へ出す
  - 対応したとみなす条件と,使うローダーのバージョンは,ローダーごとに違う
    - Fabric: Fabricがそのリリースに対応し,そのリリース用のFabric APIが出たとき.最新の安定したFabric Loaderを使い,ベータは使わない
    - Forge: そのリリース用のForgeが出たとき.推奨バージョンを使い,無ければ最新のものを使う
    - NeoForge: そのリリース用のNeoForgeが出たとき.最新の正式リリースを使い,無ければ最新のベータを使う
  - 6時間ごとに調べる.手動でも動かせる.スナップショットと,スナップショット用のローダーは対象にしない
  - 整形と検査,coreのテスト,そのjarのビルドが成功すると,自動で`main`にマージし,Releaseを動かす.失敗すると,下書きのPRが残る
  - その間に`main`が進んでも,競合しなければビルドし直さずにマージする.全てのビルドはマージの後のReleaseで行う
  - 宛先が`main`でなくなったPRと,コミットが増えたPRはマージしない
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
  - それ以外は,PRのブランチで直してpushする.PRのCIが動く (コードを直すと全てのjarをビルドする) ので,通ったら実機で確かめ,人がレビューしてマージする
- 自動で公開された後に,実機で起動,サーバ一覧の表示,参加を確かめる.修正リリースでは,モジュールの名前のバージョンでも確かめる
- 雛形は,最低のバージョンにビルドと同じバージョンが入ったまま公開される.より古いものでも動くと確かめたら,`usage.md`の表と一緒に下げるPRを`main`へ出す.マージした人が,Releaseのそのjarを入れ替える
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
  - `main`: リリースするもの.変わるたびにReleaseを更新する
  - `dev`: 開発中のModの機能
- 作業ブランチの元とPRの宛先は,変更で分ける

| 変更 | 元と宛先 | `main`へのマージ |
| --- | --- | --- |
| Modの機能の変更を1つでも含むもの | `dev` | `dev`から`main`へのPRを人がマージする |
| 新しいローダーとMinecraft (Renovate,`new-minecraft.yml`) | `main` | CIが通れば自動 |
| それに合わせる手の変更 (最低のバージョンを下げる,新しいモジュールの直しなど) | `main` | 人 |
| Modのコードでない変更 (`.github/`,`scripts/`,`docs/`,`Readme.md`,`renovate.json`,`mise.toml`,`config/`など) | `main` | 人 |

- Modの機能の変更は,jarの中身を変えうるファイル (`core/`,`Fabric/`,`Forge/`,`NeoForge/`,`gradle/`,`*.gradle.kts`,`gradle.properties`,`gradlew*`,`LICENSE`,`licenses/`) の変更.新しいローダーとMinecraftに合わせる変更は除く
- `main`へマージした人は,そのReleaseの実行 (`dev`への取り込みを含む) が成功したか確かめる
- `dev`から`main`へのPR
  - 出す前に,実機で確かめる.Actionsで,botが起こした実行 (自動のマージの後のReleaseなど) の失敗も確かめる.失敗しても通知が届かないため
  - merge commitでマージする.squashは使わない.マージした後も`dev`は消さない
  - 開いている間に`main`が`dev`に取り込まれると,最新のコミットのCIは承認を待つ.PRの「Approve workflows to run」を押すと動く
- Issueを閉じる`Closes`は`main`へのPRに書く.`dev`へのPRに書いても閉じないので,`dev`から`main`へのPRにまとめて書く
- `main`には規則 (PRの必須,承認の必須など) を付けていない.付けるなら,`new-minecraft.yml`の`POST /merges`とRenovateの自動のマージが止まらない形にする.jarのjobはPRによって動かないので,必須のチェックにしない
- `dev`へPRを出す前に,手元で`mise run build`を通す.`dev`へのPRではビルドとテストを行わないため
- PRの確認 (`.github/workflows/ci.yml`)

| PR | 内容 |
| --- | --- |
| `dev`へのPR | 整形と検査だけ |
| `main`へのPR | 全てのビルドとテスト.整形と検査も含む.ローダーのバージョンの行だけを変えたPRでは,そのjarだけをビルドする |

- `main`へのPRで,変わったのが`gradle/libs.versions.toml`のMinecraftごとの行 (`-mc<数字>`) だけなら,その行のjarだけをビルドする (`scripts/ci/modules.sh`)
  - 行の名前の先頭でランタイムを,`-mc`の後の数字でバージョンを決める.数字はバージョンのディレクトリ名から点を除いたもの (`neoforge-mc261`なら`NeoForge:26.1`)
  - それ以外のファイルや行 (`forge-gradle`など) が1つでも変わると,全てをビルドする.整形と検査とcoreのテストは,いつも行う
  - PR全体の差分で決めるので,PRに`main`を取り込んでも,`main`の変更は数えない
  - 手元では`./scripts/ci/modules.sh <base> <head>`で確かめられる.何も出なければ全てをビルドする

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
  - `main`が変わると全てをビルドする.`new-minecraft.yml`の自動のマージでは,`GITHUB_TOKEN`のpushでは動かないので,そのworkflowが動かす
  - `gradle.properties`の`version`のReleaseが無ければ,タグ`v<version>`とReleaseを作り,jarを載せて公開する.jarが1つでも欠けたら公開しない
  - そのバージョンが公開済みなら,Releaseのjarをビルドしたものに入れ替える.新しいjarを全て載せてから,ビルドに無いjarを消す.タグは動かさない
    - 同じ名前で中身が違うjarは,入れ替えずに警告を出す.`version`の上げ忘れか,ビルドに使うツールの更新か,Fabricでの修正リリースへの更新か,最低のバージョンや新しいモジュールの直しで出る
    - `version`を変えずに入れ替えるときは,そのjarをReleaseから消し,`main`でReleaseを動かす.消した名前のjarだけが新しく載る
  - `version`は人が決め,Modの機能が変わったときだけ,`dev`から`main`へのPRを出す前に上げる.ローダーの更新やMinecraftの追加では上げない
  - jarの名前は`serverunneedglobalip-<version>-<ローダー>-<Minecraft>-<ローダーのバージョン>.jar`.ローダーのバージョンはビルドに使ったもので,FabricではFabric Loaderのもの
  - リポジトリの変数`RELEASE_ENABLED`が`true`のときだけ公開する.それ以外はビルドだけを行う
  - 失敗したときや,変数を設定した後に公開するときは,Actionsの画面でReleaseを選び,`main`で`Run workflow`を押す.残った下書きや入れ替えは続きから行う
  - `main`の最新のコミットでなければ公開しない.古い実行をやり直して,古いjarに戻るのを防ぐため
  - 新しく作るときは,同じバージョンのタグが別のコミットにあると失敗する.タグを消すか,バージョンを上げる
  - GitHubのimmutable releasesは有効にしない.公開した後にjarを入れ替えられなくなる
  - ビルドとは別に,`main`を`dev`に取り込む
    - 競合すると失敗する.`dev`から作ったブランチに`main`をマージして直し,`dev`へPRを出す.次に`main`が変わると自動でやり直す
    - HTTP 403で失敗したら,workflowを変更できる自分のトークンで取り込む (`gh api 'repos/{owner}/{repo}/merges' -f base=dev -f head=main`).`.github/workflows/`を変えたPRも自動で取り込めているが,`dev`でも同じworkflowを変えていると,`GITHUB_TOKEN`では拒まれる可能性がある
- Modのランタイムの新しいバージョンがでたらrenovateでPRを作る
  - ランタイムごとに1本,`main`に出る.ビルドに使うバージョンだけを上げる
  - CIが全て成功したPRは,Renovateが次に動いたときに自動でマージする (約4時間後.1回に2本まで)
    - CIが失敗したとき,終わっていないとき,結果が無いときはマージしない
    - 止めたいPRには`stop-updating`のラベルを付ける.閉じるだけでは作り直され,マージされる
  - 新しいバージョンは約4時間ごとに調べる.RenovateのPRを1つもマージしていない間は1日1回
  - 今のモジュールのMinecraft用のものだけを提案する.スナップショット用のものは提案しない
  - NeoForgeのベータは,ベータを使っているMinecraftにだけ提案する.正式リリースが出れば,それを提案する
  - マージする前に次のバージョンが出ると,同じPRが更新される
  - ビルドが通らなければそのPRのブランチで直す.手でコミットした後は,RenovateはそのPRを更新もマージもしないので,人がマージする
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
  - 設定ファイルのコメントとModの説明も英語で書く
- ソースコードのコメント,Javadoc,コミットメッセージ,PRは英語で書く
- `docs/ja`か`docs/en`を変えるときは,両方に同じ変更をする
- Configの項目を変えるときは,`docs/ja/config`と`docs/en/config`の例のファイルも変える
  - `docs/en/config`は,デフォルトの値で作られるファイルと同じにする.`docs/ja/config`は,コメントが日本語であることだけが違う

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
    - コメントも比べられるので,項目の説明を変えると,既にあるファイルは次の起動で1回書き換わる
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
