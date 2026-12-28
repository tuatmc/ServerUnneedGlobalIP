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
mise run client <runtime:version> [oldest|newest]
mise run server <runtime:version> [oldest|newest]
mise run format
mise run build [runtime:version]
mise run test
mise run raise <a|b|c> <target>... <changelog>
```

- `mise install`は`mise.toml`のツールを入れ,`mise run setup`は開発に必要なセットアップを行う
  - JDK 25でGradleを動かし,JDK 21でcoreをコンパイルする.JDK 8と17で`core/java8`のテストを実行し,JDK 8,16,17で開発時のMinecraft 1.20.4以前を動かす
  - `mise.toml`が変わったら`mise install`をもう一度実行する.JDKが1つでも足りないと,`JDK8`,`JDK16`,`JDK17`が全て空になる
- `<runtime:version>` はディレクトリ名と同じ綴りで指定する (例: `mise run client Fabric:26.2`)
  - `client`と`server`は,そのモジュールの最も古いMinecraftとローダーで動く.`newest`を付けると最も新しいもので動く
  - Modも動く.デフォルトの設定では,`server`はSTUNサーバに問い合わせ,srv.usに本物のトンネルを開く.NeoForgeはその前にEULAを確認しない.外とつながないためには,ネットワークの無い環境で動かす
- `mise run build`は,指定がなければすべてをビルドし,全てのMinecraftを準備する.代わりに,変えたモジュールだけをビルドする
  - 指定するとそのバージョンだけをビルドし,整形と検査はしない

## ディレクトリ

- coreプログラムとそれぞれのランタイムのディレクトリがあって,各ランタイムのディレクトリに各モジュールがある
- モジュールは1つのjarを作る.名前は,そのjarが対応する範囲で最も古いMinecraftのバージョンにする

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
- ソースは共有し,各モジュールが自分のMinecraftでコンパイルする

| ディレクトリ | 置くもの |
| --- | --- |
| `core/java21/src/main` | Minecraftに触れないコード |
| `core/java21/src/minecraft`, `core/java21/src/minecraftClient` | Minecraftに触れ,ランタイムに触れないコードとリソース.`minecraftClient`はクライアント用 |
| `core/java21/src/minecraft-<バージョン>`, `core/java21/src/minecraftClient-<バージョン>` | 上のうち,Minecraftのバージョンで違うコード |
| `core/java8/src/main` | 同じ内容のJava 8用のコード |
| `core/java8/src/minecraft`, `core/java8/src/minecraftClient` | リソースと,Minecraftにもローダーにも触れないコード.JDK,`core/java8`,Minecraftが持つライブラリ (Netty, log4j, Gson, Guava),Night Configだけを使う |
| `core/java8/src/minecraft-<バージョン>`, `core/java8/src/minecraftClient-<バージョン>` | 1.17以降の,Minecraftに触れるコード.それより前はForgeとFabricでMinecraftのクラス名が違うので,`<ランタイム>/java8/src`に置く |
| `Forge/java8/declaration` | 1.12.2までの`@Mod`アノテーションで使う定数のテンプレート |
| `<ランタイム>/<core>/src/main`, `<ランタイム>/<core>/src/client` | そのcoreを使うモジュールの,ランタイムに触れるコードとリソース.`client`はクライアント用 |
| `<ランタイム>/<core>/src/main-<バージョン>`, `<ランタイム>/<core>/src/client-<バージョン>` | 上のうち,バージョンで違うコード |
| `<ランタイム>/<モジュール>/src/main` | 1つのモジュールだけのファイル |

- モジュールは,バージョンの付かないフォルダと,自分より新しくない中で最も新しいバージョンのフォルダを読む.例: `Forge/1.21.6`は`minecraft-1.20.5`と`main-1.21.6`を読む
  - バージョンの付くフォルダには,どこかのバージョンで違うクラスを全て同じ名前で置く.中身が同じものがあってもそれぞれに置く.そのようなコードは小さいクラスに分ける.mixinでは,引数の型や数が違うものがこれに当たる
  - このフォルダの名前が,それを読むモジュールの名前に無いと,ビルドは失敗する
- 上の共有のディレクトリの読み込みなど,ランタイムに共通のビルドの設定は`gradle/mod.gradle.kts`に置く
- 共有するコードはJava 21の構文で書く.`core/java8`ではJava 8の構文とAPIだけを使う
  - バージョンの付くフォルダは,モジュールの最も古いMinecraftのJava用にコンパイルする.1.17より前は8,1.17は16,1.18からは17.mixinの`compatibilityLevel`と`fabric.mod.json`の`java`も同じ値になる
  - `core/java8`のFabricのモジュールでは,クライアントのソースセットを分けない.Loomが1.18より前のMinecraftを分けられないため
  - バージョンの付くフォルダは,どれかのローダーに要るところだけに作る
  - coreのバグは`core/java21`と`core/java8`の両方で直す
- 共有するコードのテストは`Fabric/<core>/src/test`に置き,重複して実行しないように,そのcoreを使う最新のFabricのモジュールだけで実行する
- `core/java8`のテストはJava 8 (`test`) とJava 17 (`testOnJava17`) で実行する.`mise run build`は両方を,`mise run test`は前者だけを実行する
- 整形と検査は,`core`とランタイムのモジュールで1回だけ行う.その下のディレクトリのファイルはランタイムのモジュールで行う

## モジュールの宣言

- モジュールの`gradle.properties`でjarを宣言する.このファイルのあるディレクトリがモジュールになるので,足すときに他のファイルは直さない

```properties
# Forge/1.21.11/gradle.properties
version=2.0.0
changelog=First release on CurseForge.
core=java21
minecraftRange=[1.21.11,26.2)
newestMinecraft=26.1.2
loaderRange=[61.0.0,)
oldestBuildableLoader=61.0.1
newestLoader=64.1.8
```

| キー | 内容 |
| --- | --- |
| `version` | そのjarのModのバージョン |
| `changelog` | そのバージョンの変更点.遊ぶ人に向けた英語の1行.CurseForgeに表示され,jarには入らない |
| `core` | Minecraft 1.20.5以降は`java21`,1.20.4以前は`java8` |
| `minecraftRange`, `loaderRange`, `fabricApiRange` | jarが対応する範囲.Mavenの形で書き,Modの情報に入る.`fabricApiRange`はFabricだけ |
| `newestMinecraft`, `newestLoader`, `newestFabricApi` | 確認する最も新しいバージョン.範囲が`)`で終わるときだけ書き,そのときは必ず書く |
| `oldestBuildableMinecraft`, `oldestBuildableLoader`, `oldestBuildableFabricApi` | 範囲の始まりをGradleのプラグインが準備できないときに,代わりにビルドに使うバージョン |
| `mixinLevel` | `core/java21`のForgeだけ.そのMixinが`JAVA_21`を知らないときの,mixinの`compatibilityLevel` |
| `mappings` | 1.17より前でMojangの名前を使えないForgeだけ.例: `stable:12-1.7.10`.無ければ`official:<Minecraft>` |

- jarは,範囲で最も古いMinecraft,ローダー,Fabric APIでビルドする.新しいローダーが出てもjarは変わらない
  - `-Pend=newest`を付けると,Gradleは同じコードを最も新しいもので`build/newest`にコンパイルし,jarは作らない
  - `core/java8`では,比べるためだけにjarもそこに作る.コンパイルの後で名前を変えるので,その前のクラスだけでは違いが全ては分からないため
- `minecraftRange`は,より新しい1.xのバージョンに別のjarが要るなら`]`で終える.26.xでは,次に別のjarが要るバージョンを`)`で終え,修正リリースを含める
- 各ローダーの最新のモジュールだけは上限を付けない (`[26.4,)`).新しいMinecraftが出ても,そのjarが動くかもしれないため.最新のモジュールに上限があるか,他のモジュールに上限が無いか,同じローダーの2つの範囲が重なると,スクリプトのテストが失敗する
  - 同じ理由で,最新のForgeのモジュールの`pack.mcmeta`の`max_format`は,書ける最大の数にする
- `loaderRange`は始まりだけを決める.開発が終わったローダーには終わりも付ける
- Minecraftのスナップショットには対応しない.正式リリースのMinecraft向けのローダーは,範囲の始まりからベータも含めて対応する
- Minecraftのバージョンで変わらないものは`gradle/libs.versions.toml`に書く

## バージョンとjarの名前

- jarの名前は`serverunneedglobalip-<モジュール>-<version>-<ランタイム>.jar`.例: `serverunneedglobalip-26.2-2.0.0-neoforge.jar`
- jarごとにバージョン`a.b.c`を持ち,人が決める.workflowは変えない
  - `a`: coreの作り直し.`core/java8`は1から,`core/java21`は2から始める
  - `b`: 機能の追加
  - `c`: バグの修正か,上限を付けるなどの互換性の修正
  - 前のjarが動かない新しいMinecraft用のjarは,そのjarと同じ`a.b`の`a.b.0`から始める
- `mise run raise`は1つを上げ,それより下を0にし,changelogを書く.対象はcoreかモジュール

```
mise run raise c java21 "Fix the reconnect after a lost tunnel."
mise run raise b Forge:1.20.6 Fabric:26.4 "Add a button to copy the address."
```

- `dev`から`main`へのPRを出す前に,利用者にとって変わる全てのjarのバージョンを上げる.`newest...`のキーだけを変えてもjarは変わらない
  - `main`へのPRでは,バージョンがそのままでjarが変わりうるモジュールごとに通知を出す.手元では`./scripts/minecraft/changed.py --unraised <base> <head>`で確かめられる

## 新しいMinecraftのバージョンの追加

- 最新のjarには上限が無いので,新しいMinecraftでもそのまま起動する.動くか確かめ,動けばjarは公開せず,CurseForgeのファイルにバージョンを足すだけにする.動かないときだけモジュールを足す
  - 実行時にバージョンでコードを選んではいけない.コンパイラとリンターが検査できないため
- 新しい正式リリースに対応するローダーが出ると,GitHub Actions (`.github/workflows/new-minecraft.yml`) がこれを確かめる.そのローダーだけのPRを`minecraft/<ランタイム>/<バージョン>`のブランチから`main`へ出す
  - 対応したとみなす条件と,使うローダーのバージョンは,ローダーごとに違う
    - Fabric: Fabricがそのリリースに対応し,そのリリース用のFabric APIが出たとき.最新の安定したFabric Loaderを使い,ベータは使わない
    - Forge: そのリリース用のForgeが出たとき.最新のものを使う
    - NeoForge: そのリリース用のNeoForgeが出たとき.最新の正式リリースを使い,無ければ最新のベータを使う
  - 6時間ごとに調べる.手動でも動かせる.スナップショットと,スナップショット用のローダーは対象にしない
- PRが変えるのは,1つのモジュールの`gradle.properties`の`newest...`のキーだけ.修正リリース (26.4.2) でも次のバージョン (26.5) でも同じ.CIが使うバージョンで,jarには入らない.jarもその範囲もバージョンも変わらない
- 整形と検査,coreのテスト,そのモジュールの最も古いバージョンと最も新しいバージョンでのビルドが成功すると,自動で`main`にマージし,Releaseを動かす
  - その間に`main`が進んでも,競合しなければビルドし直さずにマージする.全てのビルドはマージの後のReleaseで行う
  - 宛先が`main`でなくなったPRと,コミットが増えたPRはマージしない
- そのランタイムとリリースのPR (閉じたものも含む) があれば何もしない.それがマージされるか,モジュールの範囲がそのリリースの前で終わるまで,同じ範囲のより新しいリリースのPRも出さない.例えば26.5のPRがマージされていなければ,26.4.2は確かめるが,26.5.1と26.6は確かめない
- CIが失敗すると,何もマージせず,下書きのPRが残る
  - 新しいMinecraftで,jarがゲームで不合格か,コードをコンパイルできなければ,することを書いたIssueを作る (作り方は「[実際のゲームでの確認](#実際のゲームでの確認)」).人が下の手順でモジュールを足す
    - コードを直せば1つのjarが範囲の全てで動くなら,それでもよい.PRのブランチで直し,`c`を上げる
  - それ以外の失敗では,Issueを作らない.PRの「CI」から失敗した実行を開き,失敗したjobを見る
    - ダウンロードの失敗なら,「Re-run failed jobs」を押すと,マージまで進む
    - そうでなければ,PRのブランチで原因を直す.例: 古くて新しいMinecraftを準備できないGradleのプラグイン
  - pushするとPRのCIが動く.通ったら,人がレビューしてマージする

### モジュールの追加

1. PRのブランチで,自動のコミットを`git revert HEAD`で取り消す
2. そのリリースで動かないモジュールの`minecraftRange`を,動くバージョンまでで終え (`[26.4,26.5)`など),`c`を上げる.例: `mise run raise c Fabric:26.4 "Support Minecraft 26.4.x only."`
3. `./scripts/minecraft/update.py <ランタイム> <バージョン> --new-module`を実行する
   - 1つ前のモジュールをコピーする.新しいモジュールには上限を付けない.より新しいモジュールがあれば,その前までにする.`version`は同じ`a.b`の`a.b.0`になり,`changelog`には新しいMinecraftの名前が入る
   - 1つ前のモジュールは変えない
4. コードが違うなら,「[ディレクトリ](#ディレクトリ)」のとおり,`core/java21/src/minecraft-26.5`のような新しいバージョンのフォルダを足す.1つ前のモジュールが読むフォルダのコピーから始める
5. 見つけたローダーとFabric APIが,`loaderRange`と`fabricApiRange`の始まりに入る.より古いものでも動くと確かめたら下げる
6. `usage.md`の表にモジュールを足し,前のモジュールの行に`26.4.x`のように終わりを付ける

- 手元でも,検知と書き換えができる.Python 3.11以上が要る

```
./scripts/minecraft/detect.py
./scripts/minecraft/update.py NeoForge 26.4.2
./scripts/minecraft/update.py Fabric 26.5 --new-module
```

## 実際のゲームでの確認

- `scripts/compatibility/check.py`は,jarを実際のサーバとクライアントで確かめる.範囲の片方の端のバージョン (`oldest`か`newest`) か,範囲の中のMinecraftのバージョン (`26.4`など) とその最も新しいローダーを使う.CIは両方の端で,`new-loaders.yml`は範囲の中のバージョンで行う

```
mise run build Forge:26.4
./scripts/compatibility/check.py Forge/26.4/build/libs/*.jar Forge:26.4 oldest
```

- サーバが起動し,httpsで届いた情報がサーバ一覧に出て,UDPホールパンチングで参加でき,サーバからプレイヤーのアドレスが見え,どちらのログにもModの警告とエラーが無ければ合格
- Fabricの`oldest`では,最も古いMinecraftと最も新しいローダーの組み合わせも確かめる.`neoForgeRange`があれば,NeoForgeでも確かめる
- ゲームはModの無い状態でダウンロードする.その後にModを入れ,ネットワークの無いサンドボックスで動かす.STUNサーバとhttpsのトンネルは127.0.0.1の偽物を使う
- サーバは`eula=true`で起動する.[MinecraftのEULA](https://aka.ms/MinecraftEULA)に同意する場合だけ使う
- jarが不合格なら1,ダウンロードに3回失敗したら75で終わる
- ログとスクリーンショットは`build/compatibility/results`にある.ゲームは次に使うために`build/compatibility`に残る.数GBになるので,終わったら消す
- x86_64のLinux,Python 3.12以降,`bubblewrap`,`xvfb`,`gcc`,`openssl`,`libxtst6`,`xrandr`,Mesaが必要.ウィンドウは出ない
- Renovateと`new-minecraft.yml`のPRか,`new-loaders.yml`でjarが不合格なら,Issueを作る.どの実行でも,ログはartifactの`check-failed-<ランタイム>-<バージョン>`にある
  - そのPRで,最も新しいバージョンでコードをコンパイルできないときも知らせる.人のPRではIssueを作らない
  - 開いているIssueはjarごとに1つにする.同じjarの他の失敗はコメントで足す
  - そのjarのIssueに既に書かれた失敗は,Issueが閉じていても,もう知らせない

## CI/CD

- GitHub ActionsでCI/CDを行う.miseは使わない
- ブランチ
  - `main`: リリースするもの
  - `dev`: 開発中のModの機能
- 作業ブランチの元とPRの宛先は,変更で分ける

| 変更 | 元と宛先 | `main`へのマージ |
| --- | --- | --- |
| Modの機能の変更を1つでも含むもの | `dev` | `dev`から`main`へのPRを人がマージする |
| 新しいローダーとMinecraft (Renovate,`new-minecraft.yml`) | `main` | CIが通れば自動 |
| それに合わせる手の変更 (最低のバージョンを下げる,新しいモジュールの直しなど) | `main` | 人 |
| Modのコードでない変更 (`.github/`,`scripts/`,`docs/`,`Readme.md`,`renovate.json`,`mise.toml`,`config/`など) | `main` | 人 |

- Modの機能の変更は,jarの中身を変えうるファイル (`core/`,`Fabric/`,`Forge/`,`NeoForge/`,`gradle/`,`*.gradle.kts`,`gradle.properties`,`gradlew*`,`LICENSE`,`licenses/`,`icon/icon.png`) の変更.新しいローダーとMinecraftに合わせる変更は除く
- `main`へマージした人は,そのReleaseの実行 (`dev`への取り込みを含む) が成功したか確かめる
- `dev`から`main`へのPR
  - 出す前に,変えた設定,エラーの画面,本物のsrv.usなど,CIが確かめないことを実機で確かめる.Actionsで,botが起こした実行 (自動のマージの後のReleaseなど) の失敗も確かめる.失敗しても通知が届かないため
  - merge commitでマージする.squashは使わない.マージした後も`dev`は消さない
  - 開いている間に`main`が`dev`に取り込まれると,最新のコミットのCIは承認を待つ.PRの「Approve workflows to run」を押すと動く
- Issueを閉じる`Closes`は`main`へのPRに書く.`dev`へのPRに書いても閉じないので,`dev`から`main`へのPRにまとめて書く
- `main`のrulesetはPRを必須にするが,チェックと承認は必須にしない.規則を足すなら,`new-minecraft.yml`の`POST /merges`とRenovateの自動のマージが止まらない形にする.jarのjobはPRによって動かないので,必須のチェックにしない
- `dev`へPRを出す前に,変えたモジュールを手元で`mise run build <runtime:version>`でビルドする.CIは,その変更が影響しうる全てのモジュールをビルドする
- PRの確認 (`.github/workflows/ci.yml`)
  - job `uploads`が,そのPRによってCurseForgeに上がるものの表を実行のサマリーに出す.バージョンを上げたのにchangelogが前のままなら失敗する
  - 整形と検査,coreのテスト,スクリプトのテスト (`python3 -m unittest discover -s scripts/tests`) はいつも行う
  - `dev`へのPRでも`main`へのPRでも,変更が影響しうるモジュールだけをビルドする (`scripts/minecraft/changed.py`)

| 変えたファイル | ビルドするモジュール |
| --- | --- |
| `<ランタイム>/<モジュール>/` | そのモジュール |
| `<ランタイム>/<core>/` | そのランタイムとcoreのもの |
| `<ランタイム>/`の他のファイル | そのランタイムのもの |
| `core/<core>/` (テストを除く) | そのcoreのもの |
| `docs/`, `scripts/` (`scripts/compatibility/`を除く), `icon/` (`icon.png`を除く), `config/`, `*.md`, `renovate.json`, `mise.toml`, `build.yml`以外のworkflow | 無し |
| それ以外 (`gradle/`, `build.yml`, `.github/actions/`, `scripts/compatibility/`など) | 全て |

- PR全体の差分で決めるので,PRに宛先のブランチを取り込んでも,その変更は数えない
- 手元では`./scripts/minecraft/changed.py <base> <head>`で確かめられる

- モジュールのビルド (`.github/workflows/build.yml`)
  - モジュールごとに別のjobで並列に行う.jobの一覧は`gradle.properties`のファイルから作るので,モジュールを足してもworkflowは直さない
  - jobは,jarをビルドし,範囲で最も新しいバージョンでコードをコンパイルする.両方のクラス (`core/java8`ではjarの中身) が違えば,最も新しいバージョンでjarが動かない可能性があるので,通知を出す.無害と分かっている`@ModifyArg`の保存形式の違いだけは,`scripts/compatibility/differing.py`が除く
  - その後,最も古いバージョンと最も新しいバージョンの実際のゲームでjarを確かめる (「[実際のゲームでの確認](#実際のゲームでの確認)」を参照)
  - 全て合格したときだけ,jarをartifactに上げる.再実行すると,前の試行のartifactを置き換える
  - 1つが失敗しても他は最後まで動く.失敗したjarは`Forge:26.2`のようなjobの名前で分かる
  - coreのテストは別のjobで1回だけ行う.手元では`mise run build <runtime:version>`で同じjarを作れる
- キャッシュ
  - どのjobも使うGradleのプラグインなどは,1つを共有する
  - Forgeは準備 (逆コンパイルなど) に1つ4分から8分かかるので,各モジュールの最も古いバージョンの結果を`main`で保存する.PRでは読むだけにする
    - 最も新しいバージョンの結果は保存しない.新しいローダーのたびに増え,10GBの枠から他の分が消えるため
    - モジュールの結果が`main`にできるまでと,最も新しいバージョンではいつも,jobが自分でForgeを準備する
  - FabricとNeoForgeは準備が1分ほどで済むので保存しない
- Release (`.github/workflows/release.yml`)
  - `main`が変わると全てのモジュールをビルドし,jarを30日間artifactに残す.全て合格すると,バージョンを上げたjarをCurseForgeに上げる (「[CurseForgeへの公開](#curseforgeへの公開)」を参照)
  - 同時に動くのは1つだけで,他は終わるまで待つ
  - `new-minecraft.yml`の自動のマージでは,`GITHUB_TOKEN`のpushでは動かないので,そのworkflowが動かす
  - ビルドとは別に,`main`を`dev`に取り込む
    - 競合すると失敗する.`dev`から作ったブランチに`main`をマージして直し,`dev`へPRを出す.両方が`version`を上げていたら,高いほうを残す.次に`main`が変わると自動でやり直す
    - HTTP 403で失敗したら,workflowを変更できる自分のトークンで取り込む (`gh api 'repos/{owner}/{repo}/merges' -f base=dev -f head=main`).`.github/workflows/`を変えたPRも自動で取り込めているが,`dev`でも同じworkflowを変えていると,`GITHUB_TOKEN`では拒まれる可能性がある
- Modのランタイムの新しいバージョンがでたらrenovateでPRを作る
  - ランタイムごとに1本,`main`に出る.モジュールの`newestLoader`と`newestFabricApi`だけを上げるので,jarは変わらない.CIはそのバージョンでコードをコンパイルする
  - CIが全て成功したPRは,Renovateが次に動いたときに自動でマージする (約4時間後.1回に2本まで)
    - CIが失敗したとき,終わっていないとき,結果が無いときはマージしない
    - 止めたいPRには`stop-updating`のラベルを付ける.閉じるだけでは作り直され,マージされる
  - 新しいバージョンは約4時間ごとに調べる.RenovateのPRを1つもマージしていない間は1日1回
  - 各モジュールで最も新しいMinecraft用のものだけを提案する.他は`new-loaders.yml`が確かめる.スナップショット用のものと,`loaderRange`に終わりがあるモジュールのものは提案しない
  - NeoForgeのベータは,ベータを使っているMinecraftにだけ提案する.正式リリースが出れば,それを提案する
  - マージする前に次のバージョンが出ると,同じPRが更新される
  - ビルドが通らなければそのPRのブランチで直し,直して変わるjarの`c`を上げる.手でコミットした後は,RenovateはそのPRを更新もマージもしないので,人がマージする
  - 設定は`main`の`renovate.json`が使われる.止めるときは`"enabled": false`を足して`main`に入れ,残ったPRを閉じる
- 範囲の中の古いMinecraft用の新しいローダー (`.github/workflows/new-loaders.yml`)
  - 1日1回,各jarの範囲にあるMinecraftの全てのバージョンについて,最も新しいローダーとFabric APIを調べる.確認済みの最も新しいMinecraftは除く.まだ合格していないjarを`main`からビルドし,実際のゲームで確かめる
  - PRもコミットも作らず,バージョンも変えない.jarが不合格ならIssueを作る
  - 合格したものは,最後の実行のartifactの`checked-versions`に,jarの名前で90日間残す.jarのバージョンを上げると,全てを確かめ直す
    - artifactが壊れたら消す.その前のものが使われる.全てを確かめ直すときは,残っているものを全て消す
  - 不合格のものは毎日確かめ直す.合格するか,より新しいローダーが出るか,jarのバージョンを上げるまで,実行は失敗になる.ダウンロードに3回失敗したときも実行は失敗になるが,Issueは作らない
  - 確かめないもの: 同じ日のうちにより新しいものが出たビルド,Minecraftの正確なバージョンが名前に無いFabric API (1.18.2より前の一部),終わりのある`loaderRange`より後のローダー
  - GitHubは,リポジトリに60日間動きが無いと,定期実行のworkflowを止める.Actionsでもう一度有効にする

## CurseForgeへの公開

- 変更を公開するには,jarのバージョンをchangelogと一緒に上げ (`mise run raise`),`dev`を`main`にマージする.他にすることは無い.マージの前に,PRのjob `uploads`の表を見る
- Release (`.github/workflows/release.yml`) は,その実行の全てのjarが合格すると,自分でビルドして確かめたファイルを上げる
  - `main`のコミットを,job「Plan the uploads」が成功した最後のものまでさかのぼり,そのコミットまでに持ったどれよりもバージョンが高いjarを全て上げる.だから,その前に失敗した実行のjarも漏れない.他のものだけが変わったときは,何も上げない
  - 消されたか,待っている間に取り消されたために,あるコミットの実行が何をしたかをGitHubが示さなければ,そのコミットまでのjarは上げたものとみなし,実行に警告を出す.GitHubは実行を長くても90日で消す.このとき足りなくなりうるのは,失敗した実行が残したjarだけ
    - 「Rebase and merge」など,1回のpushで複数のコミットが`main`に入ると,最後のコミットだけが実行される.GitHubのpushの一覧からそれが分かり,その実行が全てのコミットのjarを上げる
  - CurseForgeにどのファイルがあるかは調べない.`main`がそのバージョンになる前にサイトで上げたjarは,バージョンを上げたときにもう一度上がる
  - 最初の1つを上げる前に,CurseForgeがトークンを受け付けること,プロジェクトIDが数字であること,全てのMinecraftのバージョンとローダーがCurseForgeにあることを確かめる.1つでもおかしければ,何も送らない
  - プロジェクトIDが正しいプロジェクトのものかは確かめられないので,最初のマージの前にCurseForgeと見比べる.job「Check the uploads」にも表示される
  - スクリプトは`scripts/curseforge/`にある
- ファイルには,jarの範囲のうち確かめた最も新しいものまでの全てのMinecraftのリリース,ローダー,`Client`と`Server`を付ける.`Forge/1.20`にはNeoForgeも付ける.FabricのjarはFabric APIを必須にする
- 公開済みのjarが新しいMinecraftのバージョンで合格したら,そのファイルに自動でバージョンを足す (「[公開済みのファイルにMinecraftのバージョンを足す](#公開済みのファイルにminecraftのバージョンを足す)」を参照)
- 公開する前にもう一度上げたら,`changelog`には,最後に公開したものからの変更を全て書く
- 取り消しの後など,`main`に前にあったバージョンは,もう一度は上げない.代わりに`c`を上げる

### 設定

- リポジトリのSettings > Environments > `curseforge`にある.`main`の実行だけが読める

| 名前 | 種類 | 値 |
| --- | --- | --- |
| `CURSEFORGE_TOKEN` | Environment secret | <https://authors.curseforge.com/#/settings/api-tokens>で作ったトークン |
| `CURSEFORGE_PROJECT_ID` | Environment variable | プロジェクトの番号.作者用のサイトのプロジェクトの概要に出る |

- 設定したり直したりしたら,失敗したReleaseで「Re-run failed jobs」を押す

### 上げるのに失敗したとき

- 保存されなかった最初のjarで,残りも止まる.「Send the jar」のログでCurseForgeの答えを見て,原因を直し,「Re-run failed jobs」を押す.足りないjarだけを送る
- タイムアウトの後など,CurseForgeがjarを保存したか分からないときは,やり直しても送らず,job「Look for unclear uploads」が赤いまま残る.CurseForgeのプロジェクトの「Files」タブを見る
  - jarがあり,`files.json`に載せるjarなら,そのファイルIDを書き込む (「[公開済みのファイルにMinecraftのバージョンを足す](#公開済みのファイルにminecraftのバージョンを足す)」を参照).他のjarなら何もしない
  - 数分たっても無ければ,下のように手で上げる
- ビルドか確認に失敗したら,`main`の最も新しいコミットの実行をやり直すか,直したものをpushする.それより古い実行は,やり直しても何も上げない
- 足りないjarを手で上げるには,`main`でReleaseを動かし,`jars`にモジュールを`Forge:1.20 Fabric:26.4`のように書く.そのjarだけをビルドし,確かめ,上げる
  - 前に上げたかどうかは分からないので,先に「Files」タブを見る.その後,同じjarを上げるのに失敗した前の実行をやり直してはいけない
  - 次の実行がどのみち上げるjarは断る.`jars`を書かずに手で動かすと,何も上げない
- やり直せるのは30日間.その後は,足りないjarを手で上げる

### 公開済みのファイルにMinecraftのバージョンを足す

- 6時間ごとに`.github/workflows/add-minecraft-versions.yml`が,公開済みのファイルに無いMinecraftのリリースを足す.対象は,`main`でのjarの範囲のうち,確かめた最も新しいものまでの全て.26.2.1のように後から間に出たものも,`new-loaders.yml`が確かめる前でも足す.ビルドはしない.`main`で手動でも動かせる
- アップロード用のAPIではファイルの一覧を取れないので,どのファイルがあるかをブランチ`curseforge-files`の`files.json`に残す.このブランチは消してはいけない
  - 範囲がまだ広がりうるjar (`newestMinecraft`があるもの) ごとに,`version`,ファイルのID (`file`),ファイルに付いているMinecraftのバージョン (`minecraft`),ビルドしたコミット (`commit`) がある.Releaseが上げた後に書く
  - サイトでファイルのバージョンを変えたら,`minecraft`も変える.変えないと,次に足すときに元に戻ることがある
  - バージョンを自動で外すことは無い.手で外す前に,`main`からそのバージョンを無くす.残っていると,また足される
- 失敗したら6時間ごとにやり直す.どのjarかはログに出る

| エラー | すること |
| --- | --- |
| The file ID is not known | Releaseがまだそのjarを上げていなければ,先に上げる.上げていれば`files.json`に書く.IDとバージョンは「Files」タブにある |
| The code changed after the upload | そのjarの`c`を上げる.Minecraftに関係の無い変更なら,エラーのとおりに`commit`を変える |
| CurseForge did not confirm the version | サイトにそのバージョンが出ていれば,`minecraft`に足す.エラーが続くなら,サイトでも足す |
| CurseForge does not list the version,またはIDが複数 | 待つ.エラーが続くなら,CurseForgeのサポートに聞く |

## ライセンス

- 本体は MIT License ([LICENSE](../../LICENSE)). 全てのjarの直下に同梱する
- Fabric用のjarが同梱 (Jar-in-Jar) する night-config は LGPL-3.0. 全てのFabric用のjarの `licenses/night-config/` にLGPL-3.0とGPL-3.0の全文と告知を同梱する (元は `Fabric/licenses/night-config/`)
- 全てのjarが同梱する jsch はBSDライセンス. 中に含む JZlib もBSD,jBCrypt はISC. 全てのjarの `licenses/jsch/` に全文と告知を同梱する (元は `licenses/jsch/`)
- `core/java8`のForgeとNeoForge用のjarは,jschと,1.13.2まではnight-configのクラスも (1.13.2用のForgeが持つものは古すぎるため),`dev.sugawa.serverunneedglobalip.library`に移して含む.他のjarは変えていないライブラリを含む (Jar-in-Jar).移したものの告知は別に`core/java8/licenses/`にある
  - 1.17からは,ED25519に要るJava 9から16用のjschのクラスも含む.1.17より前のForgeはこのようなクラスを読めない

## 実装方針

### 名前空間

- `dev.sugawa`

### ModID

- `serverunneedglobalip`

### 文言

- ログ (infoからdebugまで全て) と例外の文言は英語で書く.画面の文は `lang/` にMinecraftの言語ごとに書く
  - 1.18.2より前のMinecraftにはslf4jが無いので,`core/java8`はlog4jでログを出す.古いlog4jはメッセージの中の`${...}`を評価するので,数,enum,リテラル以外の値は全て`LogText.of`に通す.Minecraft用のコードでは,完成した1つの文字列と,必要なら例外だけを渡す.古いlog4jには他のメソッドが無いため
  - 1.12.2までのForge用には,ビルドが言語ファイルを`.lang`に変換する
  - 設定ファイルのコメントとModの説明も英語で書く
- ソースコードのコメント,Javadoc,コミットメッセージ,PRは英語で書く
- `docs/ja`か`docs/en`を変えるときは,両方に同じ変更をする
- Configの項目を変えるときは,`docs/ja/config`と`docs/en/config`の例のファイルも変える
  - `docs/en/config`は,`core/java21`のjarがデフォルトの値で作るファイルと同じにする.`core/java8`との違いは,`GENERATE_KEY_TYPE`のデフォルトとコメント,`KEY`のコメントの例だけ.`docs/ja/config`は,コメントが日本語であることだけが違う

### Config

- 項目の一覧とデフォルトの値は [howtowork.md](howtowork.md#config) を参照
- coreはConfigのファイルを読み込まない
  - coreにConfig管理クラスがあり,各ランタイムのコードがConfigプロバイダーを渡す
  - coreはConfigプロバイダーを通して値を取得する
- `core/java21`のForge,NeoForge
  - それぞれの標準のConfig機能でConfigプロバイダーを実装する
  - NeoForgeでは,サーバの設定をプレイヤーに送らないように,サーバ用の種類 (`SERVER`.26.3以降では`SYNCED`) を使わない
  - 1.21以降のNeoForgeでは,tomlとして読めないファイルと動作中に編集されたファイルを標準の機能に作り直させず,起動時に読んだ値を使い続ける
  - 欠けた項目などを補うときに,未知の項目と利用者が書いたコメントは消える.元のファイルは`.bak`に残る
    - コメントも比べられるので,項目の説明を変えると,既にあるファイルは次の起動で1回書き換わる
  - Forgeと,1.20.5と1.20.6のNeoForgeでは,標準のConfigの定義 (`ForgeConfigSpec`,`ModConfigSpec`) でファイルを1回だけ読み,ローダーの管理には登録しない
    - 登録すると,動作中の編集で読み直されて書き換わり,停止時にも書き戻される.参加先のサーバにも値を変えられる
- `core/java8` (全てのランタイム)
  - 1つのConfigプロバイダーがNight Configでファイルを読む.1.13より前のForgeには,tomlの標準のConfig機能が無いため
  - 欠けた項目を補うときに,未知の項目とコメントは残す.元のファイルは`.bak`に残る
- `core/java21`のFabric
  - 標準のConfig機能がないので,Configプロバイダーを独自実装する
  - Forge系と同じディレクトリにある,同じ名前で同じ形式のtomlファイルを読み込む
  - tomlライブラリをFabric用のjarに組み込む
- coreが値を書くのは,自動で作ったか既定の場所にある鍵のパスを`KEY`に書くときだけ
  - 書けなければ警告して続ける.次の起動では既定の場所の同じ鍵を使う
  - 相対パスの基準は,ランタイムが渡すゲームディレクトリ
- coreが項目の値を書くときは,どのランタイムでもNight Configでファイルを読み直し,その項目だけを変えて書く
- 欠けた項目を補うときと値を書くときは,権限を変えないよう,置き換えずに上書きする.書式はNight Configが整える
  - 1.21以降のNeoForgeの標準は置き換えて書くので,登録の前に`ModConfigSpec`で直して書き,標準には直させない
  - `.bak`はForge系の標準と同じ名前で作る.NeoForgeの標準のバックアップは,Modが先に補うと動かず,privateで呼べないので自前で作る.`core/java21`のFabricは作らない
- どのランタイムでも,tomlとして読めないファイルは書き換えない
  - サーバは,理由と対処を表示してServerUnneedGlobalIPを始めない.Minecraftは動き続ける
  - クライアントは,エラーをログに出してデフォルトの値を使う

| 種類 | ファイル名 | 場所 |
| --- | --- | --- |
| `CLIENT` | `<modid>-client.toml` | `config` |
| `COMMON` | `<modid>-common.toml` | `config` |
| `SERVER` | `<modid>-server.toml` | `config` |
