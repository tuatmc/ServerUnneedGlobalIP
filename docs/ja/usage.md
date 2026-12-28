# 使い方

[English](../en/usage.md)

ServerUnneedGlobalIPは,グローバルIPアドレスやポート開放が無くても,Minecraftのサーバに参加できるようにするModです.
サーバとプレイヤーは,UDP hole punchingで直接通信します.
仕組みは [howtowork.md](howtowork.md) を参照してください.

## jarを選ぶ

使うローダーの表 ([Forge](#forge),[NeoForge](#neoforge),[Fabric](#fabric)) で,Minecraftのバージョンの行を探してください.最後の列がjarのファイル名です.

- `<バージョン>` は `1.0.0` のような,このModのバージョンです.jarごとに違うことがあります.最も新しいものを使ってください
- `.x` は,その数字で始まる全てのリリースを表します.例: 26.1.xは26.1,26.1.1,26.1.2
- 各表の最後の行のjarには,上限がありません.動作を確認したものより新しいMinecraftのバージョンでも,起動することがあります.そこで動かなければ,新しいjarを待ってください
- ローダーは,表の最低のバージョンか,それより新しいものが必要です.ベータでも構いません
- サーバとプレイヤーは,それぞれ自分のローダーとMinecraftのバージョンに合うjarを使います
- Javaは,使うMinecraftのバージョン用のものだけで足ります
- 表に無いMinecraftのバージョン,スナップショット,LANに公開したシングルプレイには対応しません

### Forge

| Minecraft | Forgeの最低バージョン | jar |
| --- | --- | --- |
| 1.7.10 | 10.13.2.1300 | `serverunneedglobalip-1.7.10-<バージョン>-forge.jar` |
| 1.8 – 1.8.9 | 11.14.0.1296 | `serverunneedglobalip-1.8-<バージョン>-forge.jar` |
| 1.9 – 1.12.2 | 12.16.0.1766 | `serverunneedglobalip-1.9-<バージョン>-forge.jar` |
| 1.13.2 | 25.0.107 | `serverunneedglobalip-1.13.2-<バージョン>-forge.jar` |
| 1.14.2 – 1.15.2 | 26.0.13 | `serverunneedglobalip-1.14.2-<バージョン>-forge.jar` |
| 1.16.1 | 32.0.19 | `serverunneedglobalip-1.16.1-<バージョン>-forge.jar` |
| 1.16.2 – 1.16.5 | 33.0.2 | `serverunneedglobalip-1.16.2-<バージョン>-forge.jar` |
| 1.17.1 | 37.0.59 | `serverunneedglobalip-1.17.1-<バージョン>-forge.jar` |
| 1.18 – 1.18.2 | 38.0.6 | `serverunneedglobalip-1.18-<バージョン>-forge.jar` |
| 1.19 – 1.19.2 | 41.0.1 | `serverunneedglobalip-1.19-<バージョン>-forge.jar` |
| 1.19.3 | 44.0.0 | `serverunneedglobalip-1.19.3-<バージョン>-forge.jar` |
| 1.19.4 | 45.0.0 | `serverunneedglobalip-1.19.4-<バージョン>-forge.jar` |
| 1.20 – 1.20.1 | 46.0.1 | `serverunneedglobalip-1.20-<バージョン>-forge.jar` |
| 1.20.2 – 1.20.4 | 48.0.0 | `serverunneedglobalip-1.20.2-<バージョン>-forge.jar` |
| 1.20.6 – 1.21.5 | 50.0.0 | `serverunneedglobalip-1.20.6-<バージョン>-forge.jar` |
| 1.21.6 – 1.21.10 | 56.0.0 | `serverunneedglobalip-1.21.6-<バージョン>-forge.jar` |
| 1.21.11 – 26.1.x | 61.0.0 | `serverunneedglobalip-1.21.11-<バージョン>-forge.jar` |
| 26.2 – 26.3.x | 65.0.0 | `serverunneedglobalip-26.2-<バージョン>-forge.jar` |
| 26.4以降 | 67.0.4 | `serverunneedglobalip-26.4-<バージョン>-forge.jar` |

### NeoForge

| Minecraft | NeoForgeの最低バージョン | jar |
| --- | --- | --- |
| 1.20.1 | 47.1.60 | `serverunneedglobalip-1.20-<バージョン>-forge.jar` |
| 1.20.2 – 1.20.4 | 20.2.21-beta | `serverunneedglobalip-1.20.2-<バージョン>-neoforge.jar` |
| 1.20.5 – 1.20.6 | 20.5.0-beta | `serverunneedglobalip-1.20.5-<バージョン>-neoforge.jar` |
| 1.21 – 1.21.10 | 21.0.82-beta | `serverunneedglobalip-1.21-<バージョン>-neoforge.jar` |
| 1.21.11 – 26.1.x | 21.11.0-beta | `serverunneedglobalip-1.21.11-<バージョン>-neoforge.jar` |
| 26.2 – 26.3.x | 26.2.0.0-beta | `serverunneedglobalip-26.2-<バージョン>-neoforge.jar` |
| 26.4以降 | 26.4.0.0-beta | `serverunneedglobalip-26.4-<バージョン>-neoforge.jar` |

- 1.20.1用のNeoForgeでは,Forge用のjarを使います

### Fabric

| Minecraft | Fabric Loaderの最低バージョン | Fabric APIの最低バージョン | jar |
| --- | --- | --- | --- |
| 1.14 – 1.15.2 | 0.12.0 | 0.2.7+build.127 | `serverunneedglobalip-1.14-<バージョン>-fabric.jar` |
| 1.16 – 1.16.1 | 0.11.0 | 0.14.0+build.371-1.16 | `serverunneedglobalip-1.16-<バージョン>-fabric.jar` |
| 1.16.2 – 1.16.5 | 0.11.0 | 0.17.2+build.396-1.16 | `serverunneedglobalip-1.16.2-<バージョン>-fabric.jar` |
| 1.17 – 1.18.2 | 0.11.3 | 0.34.9+1.17 | `serverunneedglobalip-1.17-<バージョン>-fabric.jar` |
| 1.19 – 1.19.2 | 0.14.6 | 0.55.1+1.19 | `serverunneedglobalip-1.19-<バージョン>-fabric.jar` |
| 1.19.3 | 0.14.10 | 0.68.1+1.19.3 | `serverunneedglobalip-1.19.3-<バージョン>-fabric.jar` |
| 1.19.4 | 0.14.14 | 0.75.3+1.19.4 | `serverunneedglobalip-1.19.4-<バージョン>-fabric.jar` |
| 1.20 – 1.20.1 | 0.14.21 | 0.83.0+1.20 | `serverunneedglobalip-1.20-<バージョン>-fabric.jar` |
| 1.20.2 – 1.20.4 | 0.14.22 | 0.89.0+1.20.2 | `serverunneedglobalip-1.20.2-<バージョン>-fabric.jar` |
| 1.20.5 – 1.21.10 | 0.15.10 | 0.97.5+1.20.5 | `serverunneedglobalip-1.20.5-<バージョン>-fabric.jar` |
| 1.21.11 | 0.17.3 | 0.139.4+1.21.11 | `serverunneedglobalip-1.21.11-<バージョン>-fabric.jar` |
| 26.1.x | 0.18.4 | 0.144.0+26.1 | `serverunneedglobalip-26.1-<バージョン>-fabric.jar` |
| 26.2 – 26.3.x | 0.18.4 | 0.152.1+26.2 | `serverunneedglobalip-26.2-<バージョン>-fabric.jar` |
| 26.4以降 | 0.20.0 | 0.169.2+26.4 | `serverunneedglobalip-26.4-<バージョン>-fabric.jar` |

- [Fabric API](https://modrinth.com/mod/fabric-api) も `mods` フォルダに入れます.使うMinecraftのバージョン用のものを選んでください
  - 1.14 – 1.15.2では,特に注意してください.別の1.14.x用など,バージョンの違うものを入れても,Fabricが止めないことがあります

### Minecraftのバージョンによる違い

どのバージョンでも同じように動きます.主な違いは次のとおりです.

| Minecraft | 違い |
| --- | --- |
| 1.7.10 – 1.16.1のForge | このModのサーバのpingのアイコンが,httpsの応答にかかった時間を表します.ほかでは,pingのアイコンは出ません |
| 1.16より前 | `enable-status` が無いので,サーバは一覧の情報を必ず出します |
| 1.17より前 | `ED25519` の鍵は使えません |
| 1.18より前 | `hide-online-players` が無いので,参加しているプレイヤーの名前を隠せません |
| 1.20.2より前 | `log-ips` が無いので,接続できなかったプレイヤーのアドレスが必ずコンソールに出ます |
| 1.20.4以前 | 自動で作る鍵は `ECDSA` です.1.20.5からは `ED25519` です |
| 26.3以降 | 新しく作ったサーバは,ホワイトリストが有効です |
| 26.4以降 | `allowed-connection-ids` を設定すると,IDを知っている人だけが参加できます |

## 導入

| 入れる場所 | 必要か |
| --- | --- |
| サーバ | 必要 |
| 参加するプレイヤー | このModを通して参加するなら必要 |

- jarを,サーバとクライアントのそれぞれの `mods` フォルダに入れます
- クライアントだけに入れても,通常のサーバにはこれまでどおり参加できます
- サーバだけに入れた場合,Modの無いプレイヤーは,下で伝えるアドレスで参加できません

## 始める前に

標準のSRV_USモードでは,サーバを起動すると [srv.us](https://srv.us) に自動でつなぎ,サーバの情報をhttpsで公開します.
次のことを理解し,同意できるときだけ使ってください.

- サーバのグローバルIPは,サーバアドレスを知っている人とsrv.usの運営者に見えます
- プレイヤーのグローバルIPは,サーバとsrv.usの運営者に見えます.参加する人にも伝えてください
- 参加しているプレイヤーの名前とUUIDは,サーバアドレスを知っている人とsrv.usの運営者に見えます.Minecraft 1.18以降では,`server.properties` の `hide-online-players` を `true` にすると隠せます
- srv.usは,このModとは関係のない第三者が無料で提供しているサービスです.[公式ページ](https://srv.us) の記載に従って使ってください
  - 止まることがあります.使いすぎると,費用の負担を求められることがあります
  - 接続元のIPとポート,SSHのユーザー名と鍵,接続,転送量が最大1日記録されます.通信の中身は記録しないとされています
  - 不正利用の報告を受けたときは,運営者が公開先にアクセスすることがあります

同意できないときは,[HTTPモード](#httpモードで始める) で別のサービスを使ってください.サーバを起動する前に `MODE` を変えます.
そのほかに見えるものは「[プライバシー](#プライバシー)」を参照してください.

## 始める

ゲームの通信は,サーバとプレイヤーが直接行います.srv.usは,互いのアドレスを伝え合うためだけに使います.

### サーバを建てる人

1. Modを入れてサーバを起動します.設定は要りません.コンソールに次のような行が出ます

```
Saved the srv.us host key. <鍵の種類> SHA256:... (...)
[ServerUnneedGlobalIP] Server address: <ランダムな文字>.srv.us
[ServerUnneedGlobalIP] Ready. Players can join with the server address above
```

2. `Server address` (サーバアドレス) に出たアドレスを,参加するプレイヤーにだけ伝えます

- 1行目は,srv.usのホスト鍵を保存したことを表します.初めてつないだときだけ出ます
- 3行目は,準備ができて,上のアドレスで参加できることを表します
- ポート開放は不要です.外向きの通信は,TCPの22番ポート (srv.us) とUDPを使います
- アドレスは,起動し直しても変わりません.`config` フォルダを残せば,Minecraftを更新しても変わりません
- srv.usとの接続が切れると,自動でつなぎ直します.遊んでいるプレイヤーは切れません
- Minecraft 26.3以降で新しく作ったサーバは,ホワイトリストが有効です.`/whitelist add <プレイヤー名>` で追加してください
- `allowed-connection-ids` (Minecraft 26.4以降) にIDを書いたサーバには,`<ID>@<サーバアドレス>` で参加します.IDを知らない人は,参加も一覧の情報を見ることもできません
  - IDが見える相手は「[プライバシー](#プライバシー)」を参照してください
- `server.properties` の `server-ip` は,空か `127.0.0.1` にしてください.それ以外では始まりません
- 一覧に出すアイコンは,通常のサーバと同じく,サーバのディレクトリに `server-icon.png` (64x64,約23KBまで) を置きます.ForgeではMODが多いほど上限が小さくなります

### 参加する人

1. マルチプレイの画面で「サーバーを追加」を選び,伝えられたアドレスをそのまま入れます.ポートは付けません
2. 一覧にMOTDが出るまで待ちます.5秒以上かかります
3. 一覧から選んで参加します

- 一覧でこのModのサーバと分かってから参加してください.分かる前の参加は通常の接続になり,失敗します
- 一覧には,ping以外が通常のサーバと同じように出ます.1.7.10から1.16.1のForgeでは,pingのアイコンはhttpsの応答にかかった時間を表します.人数に重ねると,参加しているプレイヤーの名前が出ます
- 「更新」を押しても,約15秒前までの人数が出ることがあります
- 人数が `???` のときは,サーバが情報を出していません.そのまま参加できます
- MODの互換性は,お使いのローダーが通常の一覧で出すものだけが出ます.何も出ないローダーもあります ([howtowork.md](howtowork.md#serverinfo) の表を参照)
- 人数の欄に赤い文で「NATチェック失敗」と出たら,自分の回線では参加できません (下の「よくあるエラー」を参照)
- サーバが止まっていると,約30秒後に「サーバーに接続できません」と出ます
- 待っている間に「サーバーを追加」などの画面を開くと,pingの動く絵が残ることがあります.「更新」を押すと直ります

## アドレスと鍵

アドレスは,SSHの鍵から決まります.鍵は最初の起動で自動で作られ,そのパスが設定の `KEY` に書かれます.

| ファイル (`config/ServerUnneedGlobalIP/`) | 内容 |
| --- | --- |
| `GENERATE_KEY_TYPE` によって `ecdsa`,`ed25519`,`rsa` | 秘密鍵.人に渡さないでください |
| 上の名前 + `.pub` | 公開鍵 |
| `known_hosts` | srv.usのホスト鍵 |

- バックアップ: 秘密鍵を,人に見られない場所に写します.なくすと,同じアドレスには戻せません
- 別のマシンへ移す: 前のサーバを止めてから,新しいサーバの `config/ServerUnneedGlobalIP/` に秘密鍵を置き,`KEY` にそのパスを書きます.同じ鍵なら,アドレスは変わりません
- アドレスを変える: サーバを止め,秘密鍵と `.pub` を消し,`KEY` を `""` にして起動します
- 1つの鍵は,1つのサーバだけで使ってください.同じ鍵のサーバが2つ動くと,参加の要求がどちらかに無作為に届きます.`config` をコピーして2台目を建てるときは,コピー先の鍵を消して `KEY` を `""` にします

### 自分の鍵を使う

`KEY` に,秘密鍵のファイルのパスを書きます.

```
KEY = "C:/Users/<名前>/minecraft_key"
```

- `.pub` は付けません.鍵の中身も貼らないでください
- 区切りは,Windowsでも `/` と書きます
- パスワード付きの鍵は使えません
- Minecraft 1.17より前では,ECDSAかRSAの鍵を使ってください.ED25519の鍵は動きません
- 相対パスは,サーバのディレクトリから始めます

### 読みやすいアドレスにする

GitHubかGitLabのアカウントがあれば,`<ユーザー名>.gh.srv.us` か `<ユーザー名>-1.gl.srv.us` でも参加できます.

1. `KEY` の鍵の `.pub` の中身を,GitHubかGitLabの自分のアカウントのSSH鍵に登録します.GitHubでは,種類に認証用 (Authentication Key) を選びます
2. `GITHUBLAB_USER` にユーザー名を書きます
3. サーバを起動し直します

```
[ServerUnneedGlobalIP] Server address: <ユーザー名>.gh.srv.us (players can also join with <ランダムな文字>.srv.us)
```

括弧の中は,ほかのアドレスでも参加できることを表します.

登録する前に,次のことを確かめてください.

- 登録した鍵は,そのアカウントのgitの操作 (読み取りと書き込み) にも使えます.読み取り専用にはできません.パスワードの無い鍵なので,サーバのファイルを見られる人は,リポジトリを書き換えられます
  - 他人と共有するサーバには置かないでください.使わなくなったら,登録を消してください
  - リポジトリのデプロイキーとして登録しても,名前のアドレスは付きません
  - 心配なら登録せず,ランダムな文字のアドレスを使ってください.サーバ専用のアカウントに登録する方法もありますが,作れるアカウントの数などは各サービスの規約に従ってください
- 名前のアドレスは,ユーザー名から推測できます
- 登録した公開鍵は `https://github.com/<ユーザー名>.keys` などで誰でも読めます.ランダムな文字のアドレスも公開鍵から計算できるので,知られます
- GitLabのユーザー名に `.` か `_` があると,名前のアドレスは使えません

アドレスを伝えた人のほかに知られたくないときは,自動で作った鍵を登録せずに使い,`.pub` も人に渡さないでください.

## HTTPモードで始める

srv.usを使わず,自分で用意したトンネル (Cloudflare Tunnelやngrokなど) でHTTPを公開するモードです.

1. サーバの `config/serverunneedglobalip-server.toml` の `MODE` を `"HTTP"` にします.ファイルがまだ無いときは,次の1行だけのファイルを作ります.残りの項目は起動したときに補われます

```
MODE = "HTTP"
```

2. サーバを起動します.`127.0.0.1` の `HTTP_PORT` (標準は `8080`) だけで待ち受けます.コンソールに次のような行が出ます

```
[ServerUnneedGlobalIP] Listening on http://127.0.0.1:8080 in HTTP mode. Publish this address as https with a tunnel such as Cloudflare Tunnel or ngrok, and tell players the tunnel host name without a port
[ServerUnneedGlobalIP] Ready. Players can join with the tunnel host name
```

1行目は,待ち受けているアドレスと,次の手順の案内です.2行目は,準備ができて,トンネルのホスト名で参加できることを表します.

3. トンネルで `http://127.0.0.1:<HTTP_PORT>` をhttpsとして公開します (下の例を参照)
4. トンネルのホスト名 (例: `example.trycloudflare.com`) を,参加するプレイヤーにだけ伝えます.`https://` とポートは付けません

- サーバのグローバルIPは,ホスト名を知っている人とトンネルの運営者に見えます.プレイヤーのグローバルIPは,サーバとトンネルの運営者に見えます
- トンネルは,各サービスの利用規約に同意したうえで使ってください
- 参加の仕方は,SRV_USモードと同じです

### トンネルの例

どちらも,各サービスの公式の文書に従って,ツールを入れてから実行してください.`8080` は `HTTP_PORT` の値です.

- Cloudflare Tunnel (アカウント無しで試せるQuick Tunnel)

```
cloudflared tunnel --url http://127.0.0.1:8080
```

  - 表示された `https://<ランダムな名前>.trycloudflare.com` のホスト名を伝えます
  - Quick Tunnelのホスト名は,起動のたびに変わります.固定したい場合は,Cloudflareの文書に従って名前付きのトンネルを作ってください

- ngrok

```
ngrok http http://127.0.0.1:8080
```

  - 表示された `Forwarding` の `https://` のホスト名を伝えます

## 設定

設定ファイルはtomlです.サーバとクライアントの `config` フォルダにあります.変更は次の起動で反映されます.

| ファイル | 使う場所 |
| --- | --- |
| `serverunneedglobalip-common.toml` | サーバとクライアント |
| `serverunneedglobalip-server.toml` | サーバ |

標準の値の例は [`serverunneedglobalip-common.toml`](config/serverunneedglobalip-common.toml) と [`serverunneedglobalip-server.toml`](config/serverunneedglobalip-server.toml) にあります.Minecraft 1.20.5以降用のjarが作るファイルと同じ値です.1.20.4以前用のjarでは,`GENERATE_KEY_TYPE` の標準の値が `ECDSA` です.このModが作るファイルのコメントは英語ですが,例には日本語のコメントを付けています.

よく変える項目は次のとおりです.全項目は [howtowork.md](howtowork.md#config) の表を参照してください.

| 名前 | ファイル | 標準の値 | 説明 |
| --- | --- | --- | --- |
| `MODE` | server | `SRV_US` | `SRV_US` か `HTTP` (大文字小文字を区別します) |
| `KEY` | server | `""` | SRV_USモードで使うSSHの秘密鍵のファイル.空のときは `config/ServerUnneedGlobalIP/` の鍵を使い (無ければ作る),そのパスをここに書く |
| `GITHUBLAB_USER` | server | `""` | `KEY` の公開鍵を登録したGitHubかGitLabのユーザー名.空でもよい |
| `GENERATE_KEY_TYPE` | server | `ED25519` (1.20.4以前は `ECDSA`) | `KEY` が空のときに使う鍵の種類 (無ければ作る).`ED25519` (1.17以降),`ECDSA`,`RSA` |
| `HTTP_PORT` | server | `8080` | 両方のモードで待ち受ける `127.0.0.1` のTCPのポート |
| `SUG_PORT` | server | `8080` | UDP hole punchingに使うUDPのポート.ルータでの開放は不要 |
| `SERVER_IP` | server | `""` | サーバのLANのIPv4アドレス.空のときは自動で取得する |
| `STUN1`, `STUN2` | common | `stun.l.google.com:19302`, `stun.cloudflare.com:3478` | NATチェックに使うSTUNサーバ (`host:port`) |

- 文字列の中の `\` は特別な意味になります.パスの区切りは `/` と書きます
- 時間の値は,1以上の整数と単位 (`ms`,`s`,`m`,`h`) で書きます.例: `5s`
- tomlとして読めないファイルは書き換えません
  - サーバは,理由と対処をコンソールに出し,このModを始めません.Minecraftのサーバは動き続けます
  - クライアントは,エラーをログに出して標準の値を使います
- 欠けた項目を補うときも,ファイルの権限は変わりません.元のファイルは,同じ権限の `.bak` に残ります.1.20.5以降のFabricは `.bak` を作りません
- 1.20.5以降のForgeとNeoForgeでは,欠けた項目を補うときに,自分で書いたコメントが消えます.日本語のコメントが付いたファイル (以前のバージョンが作ったものや,上の例をコピーしたもの) は,次の起動で1回だけ英語のコメントに書き換わります.値は変わりません

## よくあるエラー

### 参加する人の画面

| 表示 | 対処 |
| --- | --- |
| 人数の欄に「NATチェック失敗」 | 自分の回線がコーンNATでないか,STUNに届いていません.参加時の表示を見てください |
| コーンNATでないため、接続できません。 | 自分の回線がシンメトリックNATです.別の回線 (テザリングなど) を試してください |
| STUNサーバーから応答がなく、回線を確認できませんでした。 | インターネット接続と,UDPが使えるかを確かめてください |
| サーバーの情報が見つかりませんでした。 | アドレス (IDがあればIDも) の綴りと,サーバが起動しているかを確かめてください |
| サーバーから応答がありませんでした。 | サーバが起動しているかを確かめて,もう一度試してください |
| サーバーと直接通信できませんでした。 | どちらかの回線やファイアウォールがUDPを止めています.下の「WANからのパケットを落とさないNAT」も確かめてください |
| サーバーへの参加の要求が多すぎます。 | サーバに要求が集中しています.時間をおいて試してください |
| HTTPSでサーバーから正しい情報を得られませんでした。 | サーバが動いていて,srv.usかトンネルにつながっているかを,サーバを建てた人に確かめてもらってください |
| 設定ファイルの値が正しくありません。 | 続く文に出た項目を,クライアントの `config/serverunneedglobalip-common.toml` で直してください |
| 一覧に「ホスト名が見つかりません」 | アドレスの綴りを確かめてください.正しければ,サーバが動いていて,srv.usかトンネルにつながっているかを,サーバを建てた人に確かめてもらってください |
| 予期しないエラーが起きました。 | ログを添えて開発者に知らせてください |

- クライアントのログには,IPアドレスを `<IP>` に伏せて理由が出ます

### サーバのコンソール

このModがコンソールとログに出す文は,全て英語です.設定ファイルのコメントも英語です.

始められなかったときは,`[ServerUnneedGlobalIP] This mod could not start, ...` の後に `Reason:` (理由) と `Action:` (対処) が出ます.Minecraftのサーバは動き続けます.`Action:` の後,サーバを起動し直してください.

| 原因 | 表示される対処 (`Action:`) | 意味 |
| --- | --- | --- |
| シンメトリックNAT | `Change SUG_PORT in the config to another UDP port. If that does not help, change the NAT type of your router to cone NAT, or use a different network` | 設定のSUG_PORTを別のUDPのポートに変えます.直らなければ,ルータのNATの種類をコーンNATに変えるか,別の回線を使います |
| STUNから応答が無い | `Check your internet connection and that a firewall is not blocking UDP. If that does not help, change STUN1 and STUN2 in the config to other STUN servers` | インターネット接続と,ファイアウォールがUDPを止めていないかを確かめます.直らなければ,設定のSTUN1とSTUN2を別のSTUNサーバに変えます |
| `HTTP_PORT` を使えない | `Change HTTP_PORT in the config to a TCP port that no other program is using` | 設定のHTTP_PORTを,他のプログラムが使っていないTCPのポートに変えます |
| `SUG_PORT` を使えない | `Change SUG_PORT in the config to a UDP port that no other program is using` | 設定のSUG_PORTを,他のプログラムが使っていないUDPのポートに変えます |
| SSHの鍵を使えない | `Follow the instructions in the reason above` | `Reason:` に書いてあるとおりにします |
| 設定の値の誤り | `Fix the config file (serverunneedglobalip-common.toml or serverunneedglobalip-server.toml)` | 設定ファイルを直します |
| `server-ip` の指定 | `Set server-ip in server.properties to empty` | server.propertiesのserver-ipを空にします |
| そのほかの通信の失敗 | `Check your internet connection. If that does not help, set SERVER_IP in the config to the LAN IP address of this machine` | インターネット接続を確かめます.直らなければ,設定のSERVER_IPにこのマシンのLANのIPアドレスを書きます |
| Modの不具合 | `This may be a bug in the mod. Report it to the developer with this log` | Modの不具合の可能性があります.このログを添えて開発者に知らせます |

- ポートの番号によっては,コーンNATの回線でもシンメトリックNATと判定されることがあります.`SUG_PORT` を別の番号に変えると直ることがあります (原因は確かめていません)

鍵と設定ファイルの理由の例:

| 理由 | 対処 |
| --- | --- |
| The SSH private key ... does not exist | `KEY` のパスを直します.空にすると,既定の場所の鍵を使い,無ければ作ります |
| A key protected by a passphrase cannot be used | パスワード (passphrase) の無い鍵を使います.自動で作った鍵なら,パスワードはありません |
| ... is not a private key | `KEY` から `.pub` を除きます |
| ... cannot be read as an SSH private key | `ssh-keygen` で作ったED25519,ECDSA,RSAの鍵を使います.PuTTYなど別のツールの鍵は,OpenSSHの形式に変換します |
| Set KEY to the path of the private key file, not the contents of the key | 鍵の中身を消し,ファイルのパスを書きます |
| The public key file ... does not match the private key ... | `.pub` を正しいものに直すか,`.pub` を消します |
| ... could not be read: ...<br>... could not be read as TOML (UTF-8 without BOM): ... | tomlの書き方の誤りです.`Invalid integer` や `Invalid escapement` は,Windowsのパスを `\` で書いたときによく出ます.`/` に直します.`the file is not UTF-8` と出たら,ファイルをBOM無しのUTF-8で保存し直します |
| Could not create the SSH key at ... | ディレクトリの権限と空き容量を確かめます.`NoClassDefFoundError` と `Ed25519` が続くときは,`GENERATE_KEY_TYPE` を `ECDSA` にします |
| Could not use the srv.us host key file ... | ファイルとディレクトリの権限を確かめます |

SRV_USモードの動作中に出るもの:

| 表示 | 対処 |
| --- | --- |
| Cannot connect to srv.us. Reconnecting automatically. ... | `Reconnected to srv.us` か `Server address` が出れば,何もしなくてかまいません.続くときは,TCPの22番ポートへの外向きの通信が止められていないかを確かめます.Minecraft 1.17より前では,`KEY` がED25519の鍵でないかも確かめます.遊んでいるプレイヤーは切れませんが,直るまで新しく参加できません |
| The srv.us host key differs from the saved one, so the connection was stopped. ... | すぐに `known_hosts` を消さないでください.srv.usの公式の情報や別の回線で,本当に鍵が変わったかを確かめます.確かめられたときだけ,表示されたファイルを消して起動し直します |
| The address named after GITHUBLAB_USER was not assigned. ... | 表示された `Server address` のアドレスで参加できます.ユーザー名と,鍵の登録を確かめて,起動し直します |
| Could not write ... to KEY in the config file. ... | そのまま使えます.設定ファイルの権限を確かめます |

- 動作中に `Could not update the server's information. Retrying automatically.` と出たときは,続くならインターネット接続を確かめてください
- `The server list information exceeds 32767 characters` は,一覧に出す情報が大きすぎることを表します.参加には影響しません
  - `so the server icon is not shown` と続くときは,アイコンだけが出ません.`server-icon.png` を小さくして,起動し直してください
  - `even without the server icon` と続くときは,MOTD,バージョン,人数も出ません.MODの数かMOTDの長さが原因です
- `A player could not connect` の `Reason:` に `No HELLO arrived from the peer` が続くときは,下の「WANからのパケットを落とさないNAT」を確かめてください

### Minecraftとローダーの問題

このModが無くても起きるものです.

| バージョン | 問題 | 対処 |
| --- | --- | --- |
| Minecraft 1.7.10,1.8 | 接続中に,まれにゲームが落ちます | もう一度起動します |
| 1.20より前のMinecraft | 接続中に「キャンセル」を押しても,まれにそのままサーバに参加します.1.16.1以前用のForgeでは,通常のサーバでだけ起きます | サーバから切断します |
| 12.16.0.1803より前のForge (1.9) | 村人がビートルートを収穫すると,サーバが落ちます | 12.16.0.1803以上を使います |
| 1.13.2と1.14.2用のForge | 通常のサーバが「応答待機中…」のまま進まず,「サーバーに接続できません」と出ます | 「更新」を押します |
| Forge 26.0.52から27.0.47 (1.14.2,1.14.3) | 読み込み中にゲームの画面をクリックすると,ゲームが落ちます | タイトル画面が出るまでクリックしません.1.14.3では,Forge 27.0.49以上を使います |
| 1.17.1用のForge | 最近のJava 17では起動しないことがあります | Java 16を使います |
| Forge 49.0.1から49.0.3 (1.20.3,1.20.4) | ランチャーがゲームのフォルダを分けていると,クライアントが「Library directory: `libraries` does not exist」で止まります | 1.20.4では,Forge 49.0.4以上を使います.1.20.3では,ランチャーの標準のゲームフォルダを使います |

## 対応するNATと制限事項

- IPv4だけに対応します
- サーバとプレイヤーの両方が,コーンNATの回線である必要があります.シンメトリックNATやUDPが通らない回線では参加できません
- ルータのポート開放は不要です
- CGNATなどで別の家庭とグローバルIPが同じになると,同じLANと誤って判定し,参加できません
- 細い回線では,参加の直後などにパケットロスが増えることがあります
- そのほかの制限は [howtowork.md](howtowork.md#制限事項と今後の機能) を参照してください

### WANからのパケットを落とさないNAT

WAN側に届いた新しいパケットを落とさないNAT (ファイアウォールの無いLinuxのルータなど) の後ろでは,参加できないことがあります.
プレイヤー側で起きます.サーバからのパケットが,srv.usかトンネルを通る応答より先に届くためです.

- 起きると,約5秒後に「サーバーと直接通信できませんでした。」で失敗します.やり直しても,ほぼ毎回失敗します
- 対処: プレイヤー側のルータで,WAN側から届いた新しいパケットを落とすか拒否する設定にします
  - 外からルータへSSHやVPNで接続している場合は,そのポートの許可を残してください
  - ポート開放しているほかのサービスがある場合も,そのポートの許可を残してください
- 一般的な家庭用ルータは,標準でこの設定になっていると見込まれます (確かめていません)

### 一覧と参加の制限

どちらのモードでも同じです.

- サーバには一覧から参加します.一覧でこのModのサーバと分かる前の「ダイレクト接続」,`--quickPlayMultiplayer` (1.20より前は `--server`),転送 (1.20.5以降) は通常の接続になります
- 一覧では,まず通常の接続を試します.5秒以内に接続できなかったときだけ,`https://<ホスト名>/` に問い合わせます.srv.usもトンネルも25565番ポートに答えないため,一覧に出るまで5秒以上かかります
- 止まっている通常のサーバ (ポートの無いホスト名) にも,`https://<ホスト名>/` へ1回問い合わせます.表示が最大10秒遅れることがあります
- サーバは参加の要求の送り主を区別できません.アドレスを知っている第三者が要求を送り続けると,ほかのプレイヤーも参加できなくなることがあります

## Linuxのサーバでの設定

このModはUDPの受信バッファを4MiB要求します.Linuxの標準の上限 (`net.core.rmem_max`) では足りず,通信が一時的に遅くなることがあります.
ログに次の行が出たら,上限を4MiB (4194304) 以上にしてください.行には,要求したバイト数と,制限されたバイト数が出ます.

```
Requested a UDP receive buffer of 4194304 bytes, but it was limited to <数> bytes. On Linux, increase net.core.rmem_max
```

```
sudo sysctl -w net.core.rmem_max=4194304
```

再起動後も残すには,`/etc/sysctl.d/` に次の内容のファイル (例: `90-serverunneedglobalip.conf`) を置きます.

```
net.core.rmem_max = 4194304
```

- 変えた後は,Minecraftのサーバを起動し直してください
- クライアントがLinuxの場合も同じです

## プライバシー

- サーバは,次のものをhttpsで公開します.サーバアドレスを知っている人と,srv.usかトンネルの運営者に見えます
  - グローバルIPとポート,LANのIPとMinecraftのポート
  - 通常のサーバが一覧のために答えるものと同じ情報: MOTD,バージョン,アイコン,人数,参加しているプレイヤーの名前とUUID (最大12人),新しいバージョンでは署名付きチャットを必須にしているか
  - MODの情報.ローダーで違います
    - Forgeと,20.4.70-beta (1.20.4) より前のNeoForge: MODの一覧とバージョン
    - 20.4.70-beta以降のNeoForge: MODが入っていることだけ
    - Fabric: 26.3以降は,互換性の確認を宣言したMODだけ.それより前は無し
- `server.properties` で,公開する情報と相手を減らせます
  - `hide-online-players=true` (Minecraft 1.18以降): 参加しているプレイヤーの名前とUUIDを出しません.人数は出ます
  - `enable-status=false` (Minecraft 1.16以降): アドレスだけを出します.一覧のMOTDは空になり,人数は `???` になります
  - `allowed-connection-ids=<ID>` (Minecraft 26.4以降): IDを知っている人だけに出します
    - IDは,srv.usかトンネルの運営者に見えます.参加するときの直接の通信でも暗号化されないので,経路の途中で見えることがあります.ほかで使っているパスワードを書かないでください
- プレイヤーのグローバルIPとポートは,サーバと,srv.usかトンネルの運営者に見えます (httpsの暗号を解いて中継するため)
- サーバとプレイヤーのグローバルIPは,NATチェックに使うSTUNサーバ (標準ではGoogleとCloudflare) にも見えます
- srv.usの初回の接続では,相手が本物のsrv.usかを確かめられません.srv.usが,照合に使うホスト鍵の指紋を公開していないためです.2回目からは,保存した鍵と同じかを確かめます
- 自動で作る鍵には,ユーザー名やホスト名を入れません.`GITHUBLAB_USER` が空なら,srv.usにはユーザー名として `nomatch` を送ります
- `GITHUBLAB_USER` に名前を書くと,srv.usはその名前をGitHubとGitLabの両方に問い合わせて,`KEY` の公開鍵が登録されているかを調べます
- サーバのコンソールの `A player could not connect` には,相手のアドレスが付きます.Minecraft 1.20.2以降では,`server.properties` の `log-ips` を `false` にすると付きません
- `/ban-ip` は,プレイヤーの実際のIPアドレスに対して動きます

## 確かめていないこと

次の環境では動作を確かめていません.

- 別々の実際の回線どうしでの参加
- 実際のルータでの「WANからのパケットを落とさないNAT」の動作と,家庭用ルータの初期設定
- WindowsとmacOS
- `online-mode=true` のサーバ
- `GITHUBLAB_USER` を使った,名前のアドレス
- srv.usとの長時間の接続
- 実際のCloudflare Tunnelとngrokを使ったHTTPモード
- 上の表のjarでの,実際のsrv.usを使ったSRV_USモード
- 上の表の行の途中にあるMinecraftのバージョンのうち,そのバージョン用のForgeやNeoForgeのビルドが無いもの.Fabricでは,名前にそのバージョンが正確に入ったFabric APIのビルドが無いもの.行の最初と最後のバージョンと,途中のほかのバージョンは確かめています.ただし途中のものは,最も新しいローダーでだけ確かめています
- 各表の最後の行で,出たばかりのMinecraftのバージョン.ローダーが対応してから確かめます
- ほかのMODとの組み合わせ
