# 仕組み

[English](../en/howtowork.md)

## アーキテクチャ

### 従来のMinecraftの通信

```mermaid
architecture-beta
    group server_machine(server)[Server Machine]
    service server_netty(internet)[Netty] in server_machine
    service server_minecraft(server)[Minecraft] in server_machine

    group client_machine(server)[Client Machine]
    service client_netty(internet)[Netty] in client_machine
    service client_minecraft(server)[Minecraft] in client_machine

    server_minecraft:R -- L:server_netty
    server_netty:R -- L:client_netty
    client_netty:R -- L:client_minecraft
```

- サーバとクライアントの `Netty` の通信にはグローバルIPアドレスが必要

### ServerUnneedGlobalIPの通信

```mermaid
architecture-beta
    group server_machine(server)[Server Machine]
    service server_netty(internet)[Netty] in server_machine
    service server_minecraft(server)[Minecraft] in server_machine
    service server_sug(internet)[ServerUnneedGlobalIP] in server_machine

    group client_machine(server)[Client Machine]
    service client_netty(internet)[Netty] in client_machine
    service client_minecraft(server)[Minecraft] in client_machine
    service client_sug(internet)[ServerUnneedGlobalIP] in client_machine

    service signaling(cloud)[SRV_US]
    service stun(cloud)[STUN]

    server_minecraft:R -- L:server_netty
    server_netty:R -- L:server_sug
    server_sug:R -- L:client_sug
    client_sug:R -- L:client_netty
    client_netty:R -- L:client_minecraft

    server_sug:B --> T:signaling
    client_sug:B --> T:signaling
    server_sug:T --> B:stun
    client_sug:T --> B:stun
```

- サーバとクライアントの`ServerUnneedGlobalIP` の通信を UDP hole punching で行うことで、グローバルIPアドレスが不要
- 接続前に,サーバの情報と互いのアドレスをHTTPで交換する (シグナリング)
  - サーバが`127.0.0.1`でHTTPを待ち受け,外にはhttpsで公開する.公開する方法は`MODE`で選ぶ
    - `SRV_US` (default) : サーバがSSHで[srv.us](https://srv.us)につなぎ,SSHのポート転送で公開する
    - `HTTP` : 利用者が用意したCloudflare Tunnelやngrokなどのトンネルで公開する.図の`SRV_US`がそのトンネルに変わる
  - `HTTP`は`SRV_US`の部分集合で,HTTPの待ち受けとクライアントの動作は同じ
  - 接続した後の通信は,srv.usもトンネルも通らない
- STUNサーバでクライアントのパブリックIPアドレスとポートを取得
  - 2つのSTUNで同じポートから行う
  - サーバは`SUG_PORT`のUDPのポートを使う
- ServerUnneedGlobalIPはlocalhostでtcpポートを開き,Minecraft自体はlocalhostのtcpポートに接続することで、Minecraftの通信を中継する
  - サーバではServerUnneedGlobalIPが,Minecraftが待ち受けているTCPのポートに接続する
    - ポート番号はMinecraftから取得する
    - serverinfoの`<server_lan_port>`にもこのポート番号を使う
    - ServerUnneedGlobalIP側のポートは,OSが接続ごとに自動で割り当てる
  - TCPストリームを独自UDPプロトコルのストリームに流す
  - Minecraftからはlocalhostと通信しているように見える
- クライアントはサーバーのグローバルIPがクライアントと一致したとき,server_lanを使ってLAN通信を行う
  - LANで行うときは普通のMinecraftの通信

## 状態遷移

### サーバ

```mermaid
stateDiagram-v2
    [*] --> Check: 起動
    Check --> FailedCheck: チェック失敗
    FailedCheck --> [*]
    Check --> Init: チェック成功
    Init --> Idle: 初期化完了
    Idle --> Dispose: 終了
    Dispose --> [*]

    state Check {
        [*] --> CheckIP: 2つのSTUNでIPチェック
        CheckIP --> Failed: IPチェック失敗
        CheckIP --> Success: IPチェック成功
    }

    state Init {
        [*] --> Listen: HTTPの待ち受け
        Listen --> PrepareKey: SRV_USモード
        Listen --> [*]: HTTPモード
        PrepareKey --> [*]: srv.usへの接続を開始
    }

    state Idle {
        [*] --> ResolveIP: 接続要求の受信 (クライアントごと)
        ResolveIP --> Connecting: IP解決成功
        Connecting --> Connected: HELLOパケット確認
        Connected --> [*]: 終了
        ResolveIP --> [*]: IP解決失敗
        Connecting --> [*]: HELLOパケット確認失敗
    }
```

- HTTPの待ち受けか鍵の用意に失敗したら,エラーを表示してFailedCheckと同じく終わる.Minecraftは動き続ける

SRV_USモードでは,Idleと並行してsrv.usとの接続を保つ.

```mermaid
stateDiagram-v2
    [*] --> Opening: 開始
    Opening --> Published: アドレス取得
    Opening --> Waiting: 失敗
    Published --> Waiting: 切断
    Waiting --> Opening: 1秒から30秒待つ
    Opening --> Stopped: ホスト鍵の不一致
    Opening --> [*]: 終了
    Published --> [*]: 終了
    Waiting --> [*]: 終了
    Stopped --> [*]: 終了
```

### クライアント

```mermaid
stateDiagram-v2
    [*] --> Check: 起動
    Check --> FailedCheck: チェック失敗
    FailedCheck --> [*]
    Check --> Serverinfo: チェック成功
    Serverinfo --> Idle: サーバ選択
    Idle --> Dispose: 終了
    Dispose --> [*]

    state Check {
        [*] --> CheckIP: 2つのSTUNでIPチェック
        CheckIP --> Failed: IPチェック失敗
        CheckIP --> Success: IPチェック成功
    }

    state Idle {
        [*] --> Signaling: サーバにIPを送信
        Signaling --> Connecting: サーバIP取得
        Connecting --> Connected: HELLOパケット確認
        Connected --> [*]: 終了
        Signaling --> [*]: サーバIP取得失敗
        Connecting --> [*]: HELLOパケット確認失敗
    }
```

## フロー

### サーバ

#### Check

- 概要
  - 起動時に2つのSTUNサーバでIPチェックを行い,STUNが使えるか,コーンNATか,シンメトリックNATかを判定する
- 変数
  - `STUN1` : STUNサーバ1のアドレス (default: `stun.l.google.com:19302`)
  - `STUN2` : STUNサーバ2のアドレス (default: `stun.cloudflare.com:3478`)
  - `CHECK_TIMEOUT` : STUNチェックのタイムアウト時間 (default: `5s`)

```mermaid
flowchart TB
    A((起動)) --> B[STUN1,2に送信] --> C[STUN1,2の応答取得] --> D{STUN1,2からCHECK_TIMEOUT以内に応答があるか}
    D -->|Yes| E{STUN1,2の応答が同じか}
    D -->|No| F[STUNチェック失敗] --> G[StunConnectionFaildException] --> Z((終了))
    E -->|No| J[シンメトリックNAT] --> K[UnSupportedNATException] --> Z((終了))
    E -->|Yes| H[コーンNAT] --> I[Success] --> Z((終了))
```

#### Init

- 概要
  - `127.0.0.1:HTTP_PORT`でHTTPを待ち受け,serverinfoと接続要求に答える
    - serverinfoはサーバ一覧に出すサーバの情報.`GET /serverinfo`で次のJSONをUTF-8で返す
      - `{"server":"<server_ip>:<server_port>","server_lan":"<server_lan_ip>:<server_lan_port>","status":{...}}`
      - `status`は,通常の問い合わせでMinecraftが返すJSONと同じもの.MOTD,人数,参加者の名前とUUID (最大12人),バージョン,サーバアイコンと,ローダーが足すMODの情報が入る
        - 要求のたびにMinecraftから読む.Minecraftは5秒ごとに作り直す
        - 32767文字 (通常の問い合わせの上限) を超えるときは,サーバアイコンだけを除く.それでも超えるときは`status`を入れない.警告は最初の1回だけ出す
        - `server.properties`の`enable-status`が`false`のとき (Minecraft 1.16以降) も入れない.`hide-online-players`が`true`なら (1.18以降),参加者の名前とUUIDは入らない
      - `server`と`server_lan`は必須.`status`は無くてもよい.知らないキーは無視する
    - LANのIPは`SERVER_IP`で設定可能で、設定されていない場合は自動で取得する
    - Idle中も`SERVERINFO_INTERVAL`ごとに,アドレスをSTUNで調べて更新する
      - 失敗したら警告を出し,次の回でやり直す
  - HTTPのステータスや制限は,シーケンスの節を参照
  - SRV_USモードでは,続けて鍵を用意し,srv.usにつなぐ (下の「srv.usへの接続」)
- 変数
  - `MODE` : 公開する方法 (default: `SRV_US`)
  - `HTTP_PORT` : HTTPを待ち受けるTCPのポート (default: `8080`)
  - `SERVER_IP` : サーバのLANのIPアドレス (default: `""`)
  - `SERVERINFO_INTERVAL` : serverinfoのアドレスを更新する間隔 (default: `10m`)

```mermaid
flowchart TB
    A((開始)) --> B[serverinfoを作る] --> C{HTTP_PORTで待ち受けられるか}
    C -->|No| E[エラー表示]
    C -->|Yes| F{MODE}
    F -->|HTTP| D[接続要求を待つ]
    F -->|SRV_US| G{鍵を用意できるか}
    G -->|No| E
    G -->|Yes| H[srv.usへの接続を始める] --> D
```

#### srv.usへの接続

- 鍵
  - `KEY`があれば,そのファイルだけを使う
  - `KEY`が空なら,`config/ServerUnneedGlobalIP/`の`GENERATE_KEY_TYPE`の鍵を使う.無ければ作る.使った鍵のパスを`KEY`に書く
    - ファイル名は`ed25519`,`ecdsa` (256ビット),`rsa` (3072ビット).OpenSSHの形式で,秘密鍵の権限は0600 (Windowsを除く)
    - 既にある鍵は上書きしない.アドレスを失うため
  - 公開鍵は`<KEY>.pub`にある前提で読み,秘密鍵と合わなければエラーにする.無ければ秘密鍵から求める.自動で作る鍵には`.pub`も作る
  - パスワード付きの鍵は使えない
- 接続
  - `srv.us`の22番ポートにSSHでつなぐ.ユーザー名は`GITHUBLAB_USER`で,空なら`nomatch`
  - shellのチャネルを開き,すぐに1番ポートから`127.0.0.1:HTTP_PORT`への転送を要求する
    - srv.usは,shellを開いてから1秒以内に要求が無いと切る
  - アドレスは計算せず,shellの出力から取る.`https://<ラベル>.srv.us/`,`https://<ラベル>.gh.srv.us/`,`https://<ラベル>.gl.srv.us/`だけを受け取る
    - コンソールには`gh`,`gl`,ハッシュの順に表示する
  - 同じ鍵なら,ハッシュのアドレスは変わらない
  - `GITHUBLAB_USER`が正しいかは確かめない.名前のアドレスが付かなければ,警告してハッシュのアドレスで続ける
  - 転送で同時に受ける接続は64本まで
- ホスト鍵
  - 初めての接続で`config/ServerUnneedGlobalIP/known_hosts`に保存し,次からは同じ鍵だけを受け入れる
  - 合わなければ,エラーを表示して再接続をやめる.HTTPの待ち受けと中継は続ける
  - srv.usはホスト鍵の指紋を公開していないので,初めての接続では本物か確かめられない
- 再接続
  - 切れるか,つながらなければ,1秒から倍に増やして最大30秒待ち,つなぎ直す.30秒以上つながっていれば1秒に戻す
  - 10秒ごとに応答を確かめ,最長20秒で無応答に気づく
  - 最初の接続も同じで,Minecraftの起動は待たせない
  - 切れても,接続中のプレイヤーには影響しない.つなぎ直すまで,一覧の表示と新しい参加はできない

```mermaid
flowchart TB
    A((開始)) --> B[srv.usにSSHでつなぐ] --> C{ホスト鍵が保存したものと同じか}
    C -->|No| D[エラーを表示してやめる]
    C -->|Yes, 初めて| E[HTTP_PORTへの転送を要求] --> F{アドレスを受け取れたか}
    F -->|Yes| G[アドレスを表示] --> H[切れるまで待つ] --> I[警告を表示]
    F -->|No| I
    I --> J[1秒から30秒待つ] --> B
```

#### Idle

- 概要
  - クライアントからの接続要求 (`POST /connect`.以下request) を受け取ったらクライアントごとに動作する
  - requestの本文には,クライアントのIPとポートが`<client_ip>`と`<client_port>`として書かれている
  - STUNでサーバのパブリックIPとポートを取得し,応答で返す
    - serverinfoとは別に返すのは,グローバルIPが変わった場合に対応するため
  - 接続の確立中のrequestは同時に16件まで受け付け,超えた分は断る (中継中のプレイヤーは数えない)
  - `<client_ip>`がグローバルなユニキャストのIPv4でないrequestは,アドレスを返さず,HELLOパケットも送らずに断る.ホスト名を知る第三者に,LANや無関係の宛先へHELLOパケットを送らせないため
    - 断るのはプライベート (`10.0.0.0/8`,`172.16.0.0/12`,`192.168.0.0/16`),CGNAT (`100.64.0.0/10`),ループバック,リンクローカル,マルチキャスト,`0.0.0.0/8`,`240.0.0.0/4` (ブロードキャストを含む),ドキュメント用などIANAの特殊用途の範囲.STUNはNATの外側のアドレスを返すので,正しいクライアントがこれらを送ることは無い
    - 同じLANのクライアントも`<client_ip>`はグローバルIP (サーバと同じ) なので受け付ける.LANのアドレスはserverinfoの`server_lan`でクライアントだけが使い,サーバはrequestのLANのアドレスを使わない
    - 断ったことは接続の失敗としてログに出す (Minecraft 1.20.2からは,`server.properties`の`log-ips`が`true`のときだけアドレスを付ける)
  - `<client_port>`が0のrequestは,形式の誤りとしてログに出さずに断る
- 変数
  - `HELLO_TIMEOUT` : HELLOパケットのタイムアウト時間 (default: `5s`)
  - `HELLO_COUNT` : HELLOパケットの送信回数 (default: `3`)

```mermaid
flowchart TB
    A((requestを受信)) --> B{本文を読めるか}
    B -->|No| C[エラーを返す]
    B -->|Yes| J{client_ipがグローバルなIPv4か}
    J -->|No| C
    J -->|Yes| D[STUNでサーバのパブリックIPとポートを取得] --> E[応答で返す] --> F[requestのクライアントのIPとポートにHELLOパケットを送信] --> G{HELLOパケットの応答を待つ}
    G -->|Yes| H[クライアントと接続成功]
    G -->|No| I[接続失敗]
```

### クライアント

#### Check

- 概要
  - 起動時に2つのSTUNサーバでIPチェックを行い,STUNが使えるか,コーンNATか,シンメトリックNATかを判定する
- 変数
  - `STUN1` : STUNサーバ1のアドレス (default: `stun.l.google.com:19302`)
  - `STUN2` : STUNサーバ2のアドレス (default: `stun.cloudflare.com:3478`)
  - `CHECK_TIMEOUT` : STUNチェックのタイムアウト時間 (default: `5s`)

```mermaid
flowchart TB
    A((起動)) --> B[STUN1,2に送信] --> C[STUN1,2の応答取得] --> D{STUN1,2からCHECK_TIMEOUT以内に応答があるか}
    D -->|Yes| E{STUN1,2の応答が同じか}
    D -->|No| F[STUNチェック失敗] --> G[StunConnectionFaildException] --> Z((終了))
    E -->|No| J[シンメトリックNAT] --> K[UnSupportedNATException] --> Z((終了))
    E -->|Yes| H[コーンNAT] --> I[Success] --> Z((終了))
```

#### Serverinfo

- 概要
  - サーバのアドレスがポートの無いホスト名で,通常の接続ができなかったときに,`https://<ホスト名>/serverinfo`でserverinfoを取得する
    - `status`は,Minecraftが通常の問い合わせの応答を処理するのと同じコードに渡す.ping以外は,同じサーバに通常の接続をしたときと同じ表示になる
      - pingのアイコンはmixinで隠す.1.7.10から1.16.1のForgeにはMixinを持たないものがあるので,そこではアイコンがhttpsの応答にかかった時間を表す
      - 人数,人数に重ねたときの参加者名,MOTD,サーバアイコンが出る
      - `protocol`が違えば,人数の代わりに赤いバージョン名と,非互換のアイコンが出る
      - MODの互換性は,ローダーが通常の一覧で出すものだけが出る.このModは判定しない (下の表を参照)
    - `status`が無いか読めないときは,人数を`???`と表示する.参加はできる
    - serverinfoを取得できないときは,通常の接続の結果をそのまま表示する
    - NATチェックの失敗は,人数欄に赤い文で表示する.重ねたときの説明には,理由,人数,参加者名の順に並べる
      - `protocol`も違うときは,赤いバージョン名を優先する
    - 一覧のserverinfoの取得とNATチェックの結果は,処理が終わってから10秒間,失敗も含めて使い回す
      - 使い回すのは一覧の表示だけで,接続時のNATチェックは毎回行う
    - サーバ一覧の名前はプレイヤーが付けたものを使う

| ローダーとMinecraft | `status`に入るMODの情報 | 一覧の表示 |
| --- | --- | --- |
| 1.21.1までのForge | MODの一覧とバージョン | 互換か非互換の印と,重ねたときの説明 |
| 1.21.3からのForge | 同じ | 説明だけ.Forgeは印を描かない |
| 1.20.1から1.20.4の,20.4.70-betaより前のNeoForge | 同じ | 印と説明 |
| 20.4.70-betaからのNeoForge | MODが入っていることだけ | 無し |
| 26.3より前のFabric | 無し | 無し |
| 26.3からのFabric | 互換性の確認を宣言したMOD | 必須と宣言したMODが合わないときの,赤いバージョン名と非互換のアイコン |

```mermaid
flowchart TB
    A((サーバ一覧を開く)) --> B{通常の接続ができるか}
    B -->|Yes| F[通常のサーバとして処理]
    B -->|No| C{GET /serverinfoに成功したか}
    C -->|Yes| D[サーバ一覧でサーバの情報表示]
    C -->|No| F
```

#### Idle

- 概要
  - サーバに接続する際に,`POST /connect`で自分のIPとポートを送り,応答でサーバのIPとポートを受け取る
- 変数
  - `HELLO_TIMEOUT` : HELLOパケットのタイムアウト時間 (default: `5s`)
  - `HELLO_COUNT` : HELLOパケットの送信回数 (default: `3`)

```mermaid
flowchart TB
    A((サーバに接続)) --> B[POST /connectを送信] --> D{応答を受信したか}
    D -->|Yes| E[応答からサーバのIPとポートを取得] --> F[サーバのIPとポートにHELLOパケットを送信] --> G{HELLOパケットの応答を待つ}
    G -->|Yes| H[サーバと接続成功]
    G -->|No| I[接続失敗]
    D -->|No| J[接続失敗]
```

## シーケンス

- 公開
  - サーバは`127.0.0.1:HTTP_PORT`でHTTPを待ち受ける
  - SRV_USモード: サーバがsrv.usにつないで公開し,受け取ったアドレスをコンソールに出す
  - HTTPモード: 利用者がCloudflare Tunnelやngrokなどのトンネルで,このアドレスをhttpsとして公開する
    - 起動時は,待ち受けているアドレスと,トンネルで公開したホスト名をプレイヤーに伝えるよう案内する文をコンソールに出す
- 通信 (両方のモードで同じ)
  - 図の`HTTP_Relay`は,SRV_USモードではsrv.us,HTTPモードでは利用者のトンネル
  - Playerが入れるサーバアドレスは,公開したホスト名 (ポートは付けない)
    - クライアントはホスト名を小文字にして使う
    - 26.4以降では,`<ID>@<ホスト名>?<キー>=<値>`のように,Minecraftのサーバに渡す値を付けられる.参加するときにそのまま渡す.HTTPで使うのはIDだけ (下の「接続のID」)
    - クライアントは`https://<ホスト名>/` (443番ポート) に問い合わせる.証明書は通常のhttpsと同じく検証する.リダイレクトはたどらない
    - `_minecraft._tcp`のSRVレコードは通常の接続だけに使い,HTTPの宛先には使わない
  - サーバ一覧では,ポートの無いホスト名 (IPアドレスを除く) だけ,通常の接続ができなかったときにHTTPを試す
    - 通常の接続 (`_minecraft._tcp`含む) を先に始める.5秒以内に接続できれば通常のサーバとして扱い,HTTPは送らない
    - 接続できなかったか,5秒を過ぎても接続中なら`GET /serverinfo`を送る.成功すればこのModのサーバと推定し,失敗すれば通常の接続の結果をそのまま表示する
    - ホスト名そのものを解決できないアドレスには送らない
    - ホストのSRVレコードの指す名前だけを解決できないときは,すぐに`GET /serverinfo`を送る.これも失敗すれば「ホスト名が見つかりません」と表示する
    - `GET /serverinfo`が成功してから,NATチェック (STUN) を始める.このModのサーバか分からない相手のために,STUNに問い合わせない
    - ping以外を,通常のサーバと同じように表示する.結果は10秒間使い回す
  - 接続では,サーバ一覧でこのModのサーバと推定したホストだけをこのModで接続する.それ以外は通常の接続
    - ポートの付いたアドレス (`:25565`も含む) は,同じホスト名でも,一覧と接続の両方で通常のサーバとして扱う
    - 転送 (1.20.5以降) の転送先には必ずポートが付くので,`25565`なら付いていないものとして扱う
  - `GET /serverinfo`: `200`でserverinfoのJSONを返す
  - `POST /connect`: 本文は`{"client_ip":"<client_ip>","client_port":"<client_port>"}`で,値は接続ごとのNATチェック (STUN) の結果.応答は`200`で`{"server_ip":"<server_ip>","server_port":"<server_port>"}`
    - サーバはSTUNでグローバルのアドレスを調べてから返す.`CHECK_TIMEOUT`+5秒以内に返せなければ`503`
    - `client_ip`がグローバルなユニキャストのIPv4でなければ,HELLOパケットを送らずに`429`を返す
    - クライアントは30秒待つ.`CHECK_TIMEOUT`+10秒の方が長ければ,その時間待つ.`GET /serverinfo`は10秒待つ.応答の本文は128KiBまで読む
  - 本文はどれもUTF-8のJSON.エラーの本文は`{"error":"<理由>"}`
  - 応答のスレッドは32本.スレッドを待つ要求は32件までで,超えた接続はすぐ閉じる
  - 1件の要求がスレッドを使える時間は,要求を読み終えるまで5秒,`POST /connect`は読み終えてから`CHECK_TIMEOUT`+10秒.過ぎたら接続を閉じる (途中までのヘッダや,届かない本文でスレッドを占有させない)
  - srv.usかトンネルを通るので,送信元のIPは使えない.`POST /connect`は送信元を区別せず,続けて16件,その後は5秒に1件まで受け付ける

| ステータス | 意味 |
| --- | --- |
| `200` | 成功 |
| `400` | `POST /connect`の本文を読めない (`client_port`が0を含む) |
| `404` | 無いパスか,接続のIDで断った |
| `405` | メソッドが違う |
| `413` | 本文が1024バイトを超えた |
| `429` | 受け付けの制限に達した (`Retry-After`を付ける) か,接続の確立中の要求が16件を超えたか,同じクライアント (IPとポート) の要求を処理中か接続中か,`client_ip`がグローバルなユニキャストのIPv4でない |
| `503` | サーバがアドレスを返せなかった |

```mermaid
sequenceDiagram
    autonumber
    actor Player
    participant Client
    participant STUN1
    participant STUN2
    participant HTTP_Relay
    participant Server
    actor ServerConsole

    Note over STUN1, ServerConsole: サーバ起動時
    ServerConsole ->> Server: サーバ起動
    Server ->> STUN1: STUN要求
    Server ->> STUN2: STUN要求
    STUN1 -->> Server: STUN応答
    STUN2 -->> Server: STUN応答
    opt NATチェック失敗
        Server ->> ServerConsole: エラーを表示して終わる
    end
    Server ->> Server: `127.0.0.1:HTTP_PORT`でHTTP待機
    alt SRV_USモード
        Server ->> HTTP_Relay: SSHでつなぎ,HTTP_PORTへの転送を要求
        HTTP_Relay -->> Server: アドレス (`<ハッシュ>.srv.us`など)
        Server ->> ServerConsole: サーバアドレスを表示
    else HTTPモード
        Server ->> ServerConsole: 待ち受けのアドレスとトンネルの案内を表示
        Note over HTTP_Relay, ServerConsole: 利用者がトンネルで公開
    end

    Note over Player, ServerConsole: サーバ一覧画面
    Player ->> Client: サーバ一覧表示
    Note left of Client: 通常の接続(`_minecraft._tcp`含む)を先に試し,<br>5秒以内に接続できなければ<br>`GET /serverinfo`も試し,<br>HTTPが成功したとき<br>このModのサーバと推定.<br>NATチェックはHTTPの成功後
    Client ->> HTTP_Relay: HTTPでserverinfoを要求 (`GET /serverinfo`)
    HTTP_Relay -->> Server: HTTPでserverinfoを要求
    Server -->> HTTP_Relay: HTTPでserverinfoを返す (`200 OK <serverinfoのJSON>`)
    HTTP_Relay -->> Client: HTTPでserverinfoを返す
    Client ->> STUN1: STUN要求
    Client ->> STUN2: STUN要求
    STUN1 -->> Client: STUN応答
    STUN2 -->> Client: STUN応答

    Note over Player, Server: サーバに接続
    Player ->> Client: サーバに接続を選択
    Client ->> Player: 接続を確認中と表示
    Client ->> STUN1: STUN要求
    Client ->> STUN2: STUN要求
    STUN1 -->> Client: STUN応答
    STUN2 -->> Client: STUN応答
    alt NATチェック成功
        Client ->> Player: サーバに接続中と表示
    else NATチェック失敗
        Client ->> Player: コーンNATでないため接続できないと表示
    end
    Client ->> HTTP_Relay: HTTPでサーバに接続要求 (`POST /connect {"client_ip":"<client_ip>","client_port":"<client_port>"}`)
    HTTP_Relay -->> Server: HTTPでサーバに接続要求
    Server -->> STUN1: STUN要求
    Server -->> STUN2: STUN要求
    STUN1 -->> Server: STUN応答
    STUN2 -->> Server: STUN応答
    Server -->> HTTP_Relay: HTTPでサーバに接続応答 (`200 OK {"server_ip":"<server_ip>","server_port":"<server_port>"}`)
    HTTP_Relay -->> Client: HTTPでサーバに接続応答
    Client <<->> Server: HELLOパケットを送信
    Client <<->> Server: 接続開始
```

## 接続のID

- 26.4以降の`server.properties`の`allowed-connection-ids`に,コンマ区切りでIDを書いたサーバは,そのIDを付けた相手だけに答える
- クライアントは,アドレスに付いたIDを,`GET /serverinfo`と`POST /connect`の両方のクエリに`?_id=<ID>`として付ける
  - IDは`<ID>@<ホスト名>`か`<ホスト名>?_id=<ID>`で付ける.Minecraftがどちらも同じIDとして読む
  - 形とエンコード (`application/x-www-form-urlencoded`,UTF-8) は,Minecraftが通常の接続でサーバに送るものと同じ
  - 26.3以前のクライアントはIDを付けられない
- サーバは,他の処理より先にIDを確かめる.断る相手には,グローバルIPも`status`も返さず,STUNへの問い合わせもHELLOパケットの送信もしない.受け付けの制限にも数えない
  - 基準は通常の接続と同じで,Minecraftのメソッドで比べる.完全に一致するもの (大文字小文字を区別する) だけを受け入れ,`allowed-connection-ids`が空なら全て受け入れる
  - クエリの読み方もMinecraftと同じで,`_id`が複数あれば最後のものを使う.他のキーは無視する
  - 断るときは,`/serverinfo/x`などの下のパスと同じ`404`を返す.IDが要ることは知らせない.登録の無いパス (`/foo`,`/`) の`404`は,JDKの標準のHTMLなので違う.通常の接続でも,Minecraftは理由を送らずに切る
- クライアントは,断られるとこのModのサーバではないとみなし,通常の接続の結果 (「サーバーに接続できません」) を表示する
  - 同じホストでも,IDが違う項目は別のサーバとして問い合わせ,結果を使い回さない
- クライアントとサーバのどちらも,IDをログに出さない.Minecraftとローダーは,一覧のアドレスをIDごとログに出すことがある

## IP BAN

- Minecraftからは全プレイヤーが`127.0.0.1`に見えるため,そのままでは`/ban-ip`やIP BANの判定が正しく動かない
- サーバのModがプレイヤーのIPアドレスの取得を上書きし,実際のIP(UDPの送信元IP)を返す
  - requestのbodyのIPは自己申告なので使わない
  - `/ban-ip`とログイン時のBAN判定は,実際のIPに対して動く
  - 実際のIPはMinecraftが接続を閉じるまで覚えておくため,サーバが重く,プレイヤーが先に切断していても正しく見える
- BANリスト(`banned-ips.json`)の形式はバニラのまま変更しない
  - Modを外しても、通常の接続に対してそのまま有効

## 制限事項と今後の機能

- IPv4のみ対応する
  - IPv6は今後の機能
- シンメトリックNATやUDPが通らない回線は非対応 (エラーにする)
- 専用サーバだけに対応する
  - LANに公開したシングルプレイは非対応
- `server.properties`の`server-ip`を,未設定 (全アドレス) と`127.0.0.1`以外にしたサーバは非対応
- ホスト名を知っている人には,serverinfoに入るもの (サーバのグローバルIPとポート,LANのIPとMinecraftのポート,`status`の中身) が見える
  - srv.usかトンネルの運営者にも見える
  - `allowed-connection-ids`を設定したサーバでは,IDも知っている人だけに見える
  - クライアントのアドレスと接続のIDは,サーバと,srv.usかトンネルの運営者に見える
- ホスト名を秘密にできるのは,SRV_USモードでは,自動で作った鍵を登録せず,`.pub`も渡していないときだけ
  - ハッシュのホスト名は公開鍵から計算できる.GitHubやGitLabに登録した公開鍵は誰でも読める
  - `<ユーザー名>.gh.srv.us`と`<ユーザー名>-1.gl.srv.us`は推測できる
- 1つの鍵は1つのサーバだけで使う.同じ鍵の接続が2つあると,srv.usは要求をどちらかに無作為に送る
- GitLabのユーザー名に`.`か`_`があると,名前のホスト名は使えない
- サーバには,サーバ一覧から参加する
  - 一覧でこのModのサーバと推定していないホストへの直接接続,`--quickPlayMultiplayer` (1.20より前は`--server`),転送は,通常の接続になる
  - srv.usは通常の接続 (25565番ポート) に応答しないので,一覧に出るまで5秒以上かかる.応答しないトンネルも同じ
  - サーバがsrv.usにつながっていないと,通常の接続の時間切れ (30秒) の後に「接続できません」と出る
  - 通常のサーバに5秒以内に接続できないとき (止まっているときなど) は,ポートの無いホスト名なら,そのホストの443番ポートに`GET /serverinfo`を1回送る
  - ホストは動いていてMinecraftだけ止まっているサーバ (25565番がすぐ拒否され,443番が応答しない) では,バニラならすぐ出る「接続できません」が,`GET /serverinfo`の時間切れまで最大10秒遅れる.その間,一覧の問い合わせ用のスレッド (バニラは5本) を1本使うので,こうしたサーバが多いと他のサーバの表示も遅れる
- サーバは,srv.usかトンネルを通る`POST /connect`を送信元で区別できない.第三者が送り続けると,制限によって他のプレイヤーも参加できなくなることがある
- WAN側に届いた新しいパケットを落とさないNAT (ファイアウォールの無いLinuxのルータなど) の後ろでは,参加できないことがある
  - 相手のHELLOパケットが自分のHELLOより先にNATに届くと,NATが自分に別のポートを割り当てるため
  - サーバは応答を返すとすぐにHELLOを送るので,HELLOがsrv.usかトンネルを通る応答より先に届き,クライアント側のNATで起きる.応答が先に届けば起きない
  - 対処: クライアント側のルータで,WAN側から届いた新しいパケットを落とすか拒否する設定にする
    - 外からルータへSSHやVPNで接続している場合は,必要なポートの許可を残す
- CGNATなどで別の家庭とグローバルIPが同じになると,LANと誤判定して接続できない
  - hole punchingへの切り替えは今後の機能
- 送信間隔の調整は行わない
  - 参加直後など送信が集中したとき,細い回線ではパケットロスが増えることがある
  - 今後の機能
- サーバ一覧にpingを表示しない.1.7.10から1.16.1のForgeでは,アイコンがhttpsの応答にかかった時間を表す

## プロトコル

- セッションはUDPのIPアドレスとポート番号で管理するので、セッションIDは不要
  - シングルセッション前提
- payloadの長さはUDPのヘッダを見ればわかる
- 輻輳制御は不要
  - ゲームの通信はリアルタイム重視である
  - Minecraftの通信は数mbps程度であるため,輻輳制御を行うと常にApp Limitになる
  - 通信環境が悪いとTCPでもそもそもプレイができない
  - なので輻輳制御を行う必要はない
- ウィンドウ制御も不要
  - 常にApp Limitになるため
- キープアライブは不要
  - Minecraftが常に通信するため

### 再送

- 変数
  - `RETRANSMIT_TIMEOUT` : 再送タイムアウト (default: `1s`)
  - `ACK_DELAY` : DATAを受信してからACKパケットを送るまでの待ち時間 (default: `100ms`)
- seqnumはストリームのバイト位置を表す (そのDATAのpayloadの先頭が何バイト目か)
  - 32bitなので4GiBで一周する.大小の比較は差分で行う
- acknumは次に受信したいバイト位置を表す (どこまで連続して受信できたかを通知する)
  - DATAには常にacknumを載せる
    - DATAを送り合っている間は,ACKパケットを送る必要はない
- 受信側
  - 先のseqnumのDATAが届いた場合は捨てずに保持し、欠落が埋まったらまとめてTCPに流す
  - 欠落がある間 (先のDATAを保持しているか,FINのseqnumに届いていない間) は,自分が送るDATAとACKパケットにGAPフラグを立てて通知する
    - 欠落を検出しただけではACKパケットを送らない
  - ACKパケットを送るのは,DATAか欠落のあるFINを受信してから`ACK_DELAY`以内に自分のDATAを送らなかったときだけ
    - 欠落のないFINへのACKは,切断の節を参照
    - 送るDATAがない間もACKを返さないと,相手が`RETRANSMIT_TIMEOUT`で不要な再送をするため
- 送信側
  - GAPフラグの立ったパケットを受信したら,`RETRANSMIT_TIMEOUT`を待たずにacknumの位置のDATAを再送する
    - 待たずに再送するのは同じseqnumにつき1回だけ
    - acknumが進んでいないことだけでは再送しない (欠落したのか,まだ届いていないだけなのか区別できないため)
  - `RETRANSMIT_TIMEOUT`以内にACKされなかったDATAは再送する
    - このとき,ACKされていない先頭のDATAを,`RETRANSMIT_TIMEOUT`を過ぎていなくても必ず最初に送る

### 切断

- FINは送るべきDATAをすべて送信してから送る (ACKは待たない)
- FINのseqnumは,最後のDATAの次のバイト位置を表す
  - 受信側は,acknumと比べて直前のDATAの欠落に気づける
- FINの到達保証はしない (FINも,FINへのACKも再送しない)
  - FINが届かなかった場合は、Minecraft自体のタイムアウト(30秒)でTCP接続が閉じる
- 受信側
  - 欠落がなければ,`ACK_DELAY`を待たずにACKを1回送り,TCPに流し終えてMinecraftもTCPを閉じたらセッションを破棄する
  - 欠落があれば,GAPフラグで通知して再送を待つ
    - `RETRANSMIT_TIMEOUT`の5倍を過ぎたら,連続して受信できた分だけTCPに流して破棄し,警告をログに出す
  - 自分もFINを送信済みなら,待たずに破棄する
- 送信側
  - localhostのTCP接続が閉じたら,残りのDATAとFINを送る
  - 未ACKのDATAがなくなるか,FINの送信から`RETRANSMIT_TIMEOUT`の5倍を過ぎたらセッションを破棄する
    - それまでは再送とACKを続ける.届いたDATAは捨てる
  - 未ACKのデータが上限 (8MiB) に達したまま,acknumが30秒進まなければ,FINを1つ送ってセッションを破棄する (FINの送信後は,FINの送信から`RETRANSMIT_TIMEOUT`の5倍の規則に従う)

### パケット構造

- javaのDatagramPacketクラスで解析できる
- UDPのBody以下にある
- magicnumは`0xabcd`で固定
- cmdの上位1バイトはフラグ
  - `0x01` PROBE : Path MTUのプローブ (DATAANDPROBE)
  - `0x02` GAP : 受信側に欠落がある (DATA,DATAANDPROBE,ACKにつけられる)

#### HELLO

```
0                   2                   4
+-------------------+-------------------+
| magicnum          | cmd(hello) 0x0000 |
+-------------------+-------------------+

```

#### DATA

- PayloadサイズはPath MTUにちょうど収まるようにする
  - Payloadサイズ1200バイトから始め,DATAANDPROBEで把握する
  - DFビットを立てて送る (経路の途中で分割されると把握できないため)
  - Java 8用のcoreは,DATAANDPROBEを使わず,DFビットも立てずに,常に1200バイト以下で送る.DATAANDPROBEの受信はできる

```
0                   2                   4
+-------------------+-------------------+
| magicnum          | cmd(data) 0x0001  |
+-------------------+-------------------+
| seqnum                                |
+---------------------------------------+
| acknum                                |
+---------------------------------------+
| payload ...                           |
+---------------------------------------+
```

#### DATAANDPROBE

- MTUを把握するためにDATAを送りながらプローブを行う
- payloadのサイズを調整することで、Path MTUを把握する
  - 確定済みのサイズ (最初は1200バイト) より大きいpayloadをDATAANDPROBEで送る
  - ACKされたらそのサイズを確定し,以降のDATAはそのサイズで送る
  - ドロップしたら (再送が必要になったら),確定済みのサイズをPath MTUと判定してプローブを終える
    - ドロップしたDATAANDPROBEの中身は,確定済みのサイズに分割してDATAで再送する
  - 上限は自分のインターフェースのMTUに収まるサイズ
  - プローブ中にパケットロスしてもあまり影響ないのでそのままにする
- 受信側はDATAと同じに扱う

```
0                   2                   4
+-------------------+-------------------+
| magicnum          | cmd(data) 0x0101  |
+-------------------+-------------------+
| seqnum                                |
+---------------------------------------+
| acknum                                |
+---------------------------------------+
| payload ...                           |
+---------------------------------------+
```

#### ACK

- 返すDATAがないときだけ送る (再送の節を参照)

```
0                   2                   4
+-------------------+-------------------+
| magicnum          | cmd(ack) 0x0002   |
+-------------------+-------------------+
| acknum                                |
+---------------------------------------+
```

#### FIN

- 8バイトちょうど.GAPとPROBEは付けられない
- seqnumは送った全バイト数 (DATAを送っていなければ0).FIN自体は1バイトも消費しない

```
0                   2                   4
+-------------------+-------------------+
| magicnum          | cmd(fin) 0x0003   |
+-------------------+-------------------+
| seqnum                                |
+---------------------------------------+
```

## Config

- 読み込み方とファイルの場所は [development.md](development.md#config) を参照
- 種類
  - `CLIENT` : クライアントのみ
  - `COMMON` : サーバとクライアントの両方
  - `SERVER` : サーバのみ

| 名前 | デフォルト | 種類 | 説明 |
| --- | --- | --- | --- |
| `STUN1` | `stun.l.google.com:19302` | `COMMON` | STUNサーバ1のアドレス |
| `STUN2` | `stun.cloudflare.com:3478` | `COMMON` | STUNサーバ2のアドレス |
| `CHECK_TIMEOUT` | `5s` | `COMMON` | STUNチェックのタイムアウト時間.サーバが`20s`より長くするなら,クライアントも同じ値にする |
| `HELLO_TIMEOUT` | `5s` | `COMMON` | HELLOパケットのタイムアウト時間 |
| `HELLO_COUNT` | `3` | `COMMON` | HELLOパケットの送信回数 |
| `RETRANSMIT_TIMEOUT` | `1s` | `COMMON` | 再送タイムアウト |
| `ACK_DELAY` | `100ms` | `COMMON` | DATAを受信してからACKパケットを送るまでの待ち時間 |
| `SERVER_IP` | `""` | `SERVER` | サーバのLANのIPアドレス.空のときは自動で取得する |
| `SERVERINFO_INTERVAL` | `10m` | `SERVER` | serverinfoのアドレスを更新する間隔 |
| `SUG_PORT` | `8080` | `SERVER` | UDP hole punchingに使うUDPのポート |
| `HTTP_PORT` | `8080` | `SERVER` | HTTPを待ち受ける`127.0.0.1`のTCPのポート |
| `MODE` | `SRV_US` | `SERVER` | サーバを公開する方法.`SRV_US`か`HTTP`.大文字小文字を区別する |
| `KEY` | `""` | `SERVER` | `SRV_US`モードで使うSSHの秘密鍵のファイル.相対パスはサーバのディレクトリから.区切りは`/`.空のときは`./config/ServerUnneedGlobalIP/`の鍵を使い (無ければ作る),そのパスをここに書く |
| `GITHUBLAB_USER` | `""` | `SERVER` | `KEY`の公開鍵を登録したGitHubかGitLabのユーザー名.空でもよい |
| `GENERATE_KEY_TYPE` | `ED25519` (1.20.4以前向けのjarは`ECDSA`) | `SERVER` | `KEY`が空のときに使う鍵の種類 (無ければ作る).`ED25519` (Minecraft 1.17以降),`ECDSA`,`RSA`.大文字小文字を区別する |

