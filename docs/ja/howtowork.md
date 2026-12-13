# 仕組み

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

    service signaling(cloud)[Signaling(ntfy.sh)]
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
- `ntfy.sh` をシグナリングサーバとして使用
  - NgrokやCloudflare Tunnelなどのトンネリングサービスを使い,HTTPでも可能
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

    state Idle {
        [*] --> ResolveIP: Ntfy 通知受信 (クライアントごと)
        ResolveIP --> Signaling: IP解決成功
        Signaling --> Connecting: クライアントIP取得
        Connecting --> Connected: HELLOパケット確認
        Connected --> [*]: 終了
        ResolveIP --> [*]: IP解決失敗
        Signaling --> [*]: クライアントIP取得失敗
        Connecting --> [*]: HELLOパケット確認失敗
    }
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
        [*] --> Signaling: NtfyにIPを通知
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
  - ランダムな文字列でNtfyのトピックを作成
    - トピックが被ってもいいようにプレフィックスに `serverunneedglobalip-` を付与する
    - ユーザーが設定可能 (default: `""`)
      - 最大の長さが64文字なのでプレフィックスを考慮して最大43文字まで
    - 設定されていない場合はランダムな文字列を生成
      - urlなので12文字の小文字英数字
      - 生成したトピックは設定ファイルの`TOPIC`に書き,次の起動からも同じアドレスにする
      - 書けなければ警告を出し,生成したトピックで続ける.この場合は次の起動でアドレスが変わる
    - NtfyにMotd等のserverinfoとサーバのLANのIPとポートを送信
      - サーバアイコンは送らない (Ntfyのメッセージは4096バイトまでのため.今後の機能)
      - tagsで`serverinfo`をつける
      - titleは`serverunneedglobalipmessage`をつける
      - LANのIPは`SERVER_IP`で設定可能で、設定されていない場合は自動で取得する
      - bodyは次のJSONをUTF-8で送る
        - `{"server":"<server_ip>:<server_port>","server_lan":"<server_lan_ip>:<server_lan_port>","motd":"<motd>","version":{"name":"<version>","protocol":<protocol>}}`
        - `motd`は装飾(`§`)と改行を含めてそのまま送る
        - `server`と`server_lan`は必須.知らないキーは無視する
        - サーバ名と人数は送らない (人数は再送の間隔が長く,古くなるため)
      - bodyは4095バイト以下にする.超えるときは`motd`の末尾を削る (4096バイト以上は添付ファイルに変わるため)
      - Idle中も`SERVERINFO_INTERVAL`ごとに再送する (Ntfyのキャッシュは12時間で消えるため)
      - 再送に失敗したら10分後に再試行する (`SERVERINFO_INTERVAL`が10分より短ければその間隔)
      - Ntfyの制限で送信を拒否されたらエラーにする
    - serverinfoを送ったらクライアントの通知を待つ
      - titleは`serverunneedglobalipmessage`, tagsは`request`でフィルタリング
      - ボディにクライアントのIPアドレスとポートが書かれている
- 変数
  - `TOPIC` : Ntfyのトピック (default: `""`)
  - `SERVER_IP` : サーバのLANのIPアドレス (default: `""`)
  - `SERVERINFO_INTERVAL` : serverinfoを再送する間隔 (default: `10h`)

```mermaid
flowchart TB
    A((開始)) --> B{TOPICが設定されているか}
    B -->|Yes| C[TOPICを使用] --> E[TOPICでserverinfoを通知]
    B -->|No| D[ランダムな文字列を生成] --> G[設定ファイルのTOPICに書く] --> E
    E --> F[クライアントの通知を待つ]
    
```

#### Idle

- 概要
  - クライアントからの通知を受け取ったらクライアントごとに動作する
  - `request`のtagの通知を受け取ったら、STUNでクライアントのパブリックIPとポートを取得し、Ntfyに`response`と`<client_ip>:<client_port>`のtagで通知する
    - bodyはサーバのIPとポートを`<server_ip>:<server_port>`の形式で通知する
    - Idleで再び送るのはグローバルIPが変わった場合に対応するため
    - `request`のbodyには`<client_ip>:<client_port>`の形式で通知される
  - 接続の確立中のrequestは同時に16件まで受け付け,超えた分は捨てる (中継中のプレイヤーは数えない)
  - `<client_ip>`がグローバルなユニキャストのIPv4でないrequestは,返信もHELLOパケットも送らずに捨てる.トピックを知る第三者に,LANや無関係の宛先へHELLOパケットを送らせないため
    - 捨てるのはプライベート (`10.0.0.0/8`,`172.16.0.0/12`,`192.168.0.0/16`),CGNAT (`100.64.0.0/10`),ループバック,リンクローカル,マルチキャスト,`0.0.0.0/8`,`240.0.0.0/4` (ブロードキャストを含む),ドキュメント用などIANAの特殊用途の範囲.STUNはNATの外側のアドレスを返すので,正しいクライアントがこれらを送ることは無い
    - 同じLANのクライアントも`<client_ip>`はグローバルIP (サーバと同じ) なので受け付ける.LANのアドレスはserverinfoの`server_lan`でクライアントだけが使い,サーバはrequestのLANのアドレスを使わない
    - 捨てたことは接続の失敗としてログに出す (`server.properties`の`log-ips`が`true`のときだけアドレスを付ける)
  - `<client_port>`が0のrequestは,形式の誤りとしてログに出さずに捨てる
- 変数
  - `HELLO_TIMEOUT` : HELLOパケットのタイムアウト時間 (default: `5s`)
  - `HELLO_COUNT` : HELLOパケットの送信回数 (default: `3`)

```mermaid
flowchart TB
    A((Ntfyのrequest通知受信)) --> B{Modの通信か}
    B -->|No| C[無視]
    B -->|Yes| J{client_ipがグローバルなIPv4か}
    J -->|No| C
    J -->|Yes| D[STUNでサーバのパブリックIPとポートを取得] --> E[Ntfyにresponse通知を送信] --> F[requestのクライアントのIPとポートにHELLOパケットを送信] --> G{HELLOパケットの応答を待つ}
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
  - サーバのアドレスが `<TOPIC>.sug` の形式で指定されている場合、Ntfyの `serverunneedglobalip-<TOPIC>` でserverinfoを取得する
    - キャッシュにserverinfoが複数ある場合は最新のものを使う
    - サーバアイコンは送らない (HTTPモードも同じ).一度参加したサーバは,Minecraftが保存したアイコンが出る
    - serverinfoを取得できないときは,MOTDの位置に理由を赤い文で表示する
    - NATチェックの失敗は,人数欄に赤い文で表示する
    - 一覧のserverinfoの取得とNATチェックの結果は,処理が終わってから10秒間,失敗も含めて使い回す
      - 使い回すのは一覧の表示だけで,接続時のNATチェックは毎回行う
    - サーバ一覧の名前はプレイヤーが付けたものを使う
    - `protocol`が違うときは,通常のサーバと同じくバージョンの違いを表示する
    - 人数は`???`と表示する

```mermaid
flowchart TB
    A((サーバ一覧を開く)) --> B{サーバのアドレスが<TOPIC>.sugか}
    B -->|Yes| C[Ntfyのserverunneedglobalip-TOPICでserverinfoを取得] --> D[サーバ一覧でサーバの情報表示]
    B -->|No| F[通常のサーバアドレスとして処理]
```

#### Idle

- 概要
  - サーバに接続する際に、Ntfyに`request`のtags,bodyに`<client_ip>:<client_port>`の形式で通知する
  - `serverunneedglobalip-<TOPIC>`を`response`と`<client_ip>:<client_port>`のtagsでフィルタリングして通知を受け取る
    - bodyにはサーバのIPとポートが`<server_ip>:<server_port>`の形式で通知される
    - request通知の送信結果に含まれるメッセージの`id`を`since=<id>`で指定する
      - 待ち受けを始める前に届いたresponse通知を取りこぼさないため
- 変数
  - `HELLO_TIMEOUT` : HELLOパケットのタイムアウト時間 (default: `5s`)
  - `HELLO_COUNT` : HELLOパケットの送信回数 (default: `3`)

```mermaid
flowchart TB
    A((サーバに接続)) --> B[Ntfyにrequest通知を送信] --> C[sinceにrequestのidを指定してNtfyのresponse通知を待つ] --> D{response通知を受信したか}
    D -->|Yes| E[response通知のbodyからサーバのIPとポートを取得] --> F[サーバのIPとポートにHELLOパケットを送信] --> G{HELLOパケットの応答を待つ}
    G -->|Yes| H[サーバと接続成功]
    G -->|No| I[接続失敗]
    D -->|No| J[接続失敗]
```

## シーケンス

- Ntfyモード
- Playerが入れるサーバアドレスは `<TOPIC>.sug` の形式で指定する
  - 最後が `.sug` で終わるかどうかで判定する

```mermaid
sequenceDiagram
    autonumber
    actor Player
    participant Client
    participant STUN1
    participant STUN2
    participant Ntfy
    participant Server
    actor ServerConsole

    Note over STUN1, ServerConsole: サーバ起動時
    ServerConsole ->> Server: サーバ起動
    Server ->> STUN1: STUN要求
    Server ->> STUN2: STUN要求
    STUN1 -->> Server: STUN応答
    STUN2 -->> Server: STUN応答
    alt NATチェック成功
        Server ->> ServerConsole: `<TOPIC>.sug`を表示
    else NATチェック失敗
        Server ->> ServerConsole: エラー表示
    end
    Server ->> Ntfy: serverinfo通知(`tags:"serverinfo"`,`body:"<serverinfoのJSON>"`)
    Server ->> Ntfy: request通知を待ち受け(tagsを`"request"`でフィルタリング)

    Note over Player, Ntfy: サーバ一覧画面
    Player ->> Client: サーバ一覧表示
    par serverinfo取得とNATチェック 
        Client ->> Ntfy: serverunneedglobalip-<TOPIC>でserverinfoを取得
    and
        Client ->> STUN1: STUN要求
        Client ->> STUN2: STUN要求
    end

    Ntfy -->> Client: serverinfoを返す
    STUN1 -->> Client: STUN応答
    STUN2 -->> Client: STUN応答
    Client -->> Player: サーバ一覧表示
    
    alt NATチェック成功
        Client ->> Player: 普通にサーバ情報を表示
    else NATチェック失敗
        Client ->> Player: サーバ情報を表示するがエラーを表示
    end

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
    Client ->> Ntfy: request通知を送信(`"tags":"request"`,`"body":"<client_ip>:<client_port>"`)
    Client ->> Ntfy: response通知を待ち受け(`since=<requestのid>`,tagsを`"response,<client_ip>:<client_port>"`でフィルタリング)
    Ntfy -->> Server: request通知を送信(`"tags":"request"`,`"body":"<client_ip>:<client_port>"`)
    Server ->> STUN1: STUN要求
    Server ->> STUN2: STUN要求
    STUN1 -->> Server: STUN応答
    STUN2 -->> Server: STUN応答
    Server ->> Ntfy: response通知を送信(`"tags":"response,<client_ip>:<client_port>",`"body":"<server_ip>:<server_port>"`)
    Ntfy -->> Client: response通知を送信(`"tags":"response,<client_ip>:<client_port>",`"body":"<server_ip>:<server_port>"`)
    Client <<->> Server: HELLOパケットを送信
    Client <<->> Server: 接続開始
```

- HTTPモード
  - サーバは`127.0.0.1:HTTP_PORT`でHTTPを待ち受ける.利用者がCloudflare Tunnelやngrokなどのトンネルで,このアドレスをhttpsとして公開する
    - Ntfyには何も送らない.`TOPIC`は使わない
    - 起動時は`<TOPIC>.sug`の代わりに,待ち受けているアドレスと,トンネルで公開したホスト名をプレイヤーに伝えるよう案内する文をコンソールに出す
  - Playerが入れるサーバアドレスは,トンネルが公開するホスト名 (ポートは付けない)
    - クライアントは`https://<ホスト名>/` (443番ポート) に問い合わせる.証明書は通常のhttpsと同じく検証する.リダイレクトはたどらない
    - `_minecraft._tcp`のSRVレコードは通常の接続だけに使い,HTTPの宛先には使わない
  - サーバ一覧では,ポートの無いホスト名 (IPアドレスと`.sug`を除く) だけ,通常の接続ができなかったときにHTTPを試す
    - 通常の接続 (`_minecraft._tcp`含む) を先に始める.5秒以内に接続できれば通常のサーバとして扱い,HTTPは送らない
    - 接続できなかったか,5秒を過ぎても接続中なら`GET /serverinfo`を送る.成功すればsugのサーバと推定し,失敗すれば通常の接続の結果をそのまま表示する
    - 名前を解決できないアドレスには送らない
    - `GET /serverinfo`が成功してから,NATチェック (STUN) を始める.このModのサーバか分からない相手のために,STUNに問い合わせない
    - 表示はNtfyモードと同じ (MOTD,バージョン,人数は`???`,アイコンは送らない).結果は10秒間使い回す
  - 接続では,サーバ一覧でsugのサーバと推定したホストだけをこのModで接続する.それ以外は通常の接続
  - `GET /serverinfo`: `200`でNtfyモードと同じJSONを返す (4095バイト以下)
  - `POST /connect`: 本文は`{"client_ip":"<client_ip>","client_port":"<client_port>"}`で,値は接続ごとのNATチェック (STUN) の結果.応答は`200`で`{"server_ip":"<server_ip>","server_port":"<server_port>"}`
    - サーバはSTUNでグローバルのアドレスを調べてから返す.`CHECK_TIMEOUT`+5秒以内に返せなければ`503`
    - `client_ip`がグローバルなユニキャストのIPv4でなければ,Ntfyモードと同じくHELLOパケットを送らずに`429`を返す
    - クライアントは`CHECK_TIMEOUT`+10秒待つ.`GET /serverinfo`は10秒待つ.応答の本文は64KiBまで読む
  - 本文はどれもUTF-8のJSON.エラーの本文は`{"error":"<理由>"}`
  - 応答のスレッドは32本.スレッドを待つ要求は32件までで,超えた接続はすぐ閉じる
  - 1件の要求がスレッドを使える時間は,要求を読み終えるまで5秒,`POST /connect`は読み終えてから`CHECK_TIMEOUT`+10秒.過ぎたら接続を閉じる (途中までのヘッダや,届かない本文でスレッドを占有させない)
  - トンネルを通るので,送信元のIPは使えない.`POST /connect`は送信元を区別せず,続けて16件,その後は5秒に1件まで受け付ける (ntfy.shの間隔と同じ)

| ステータス | 意味 |
| --- | --- |
| `200` | 成功 |
| `400` | `POST /connect`の本文を読めない (`client_port`が0を含む) |
| `404` | 無いパス |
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
    alt NATチェック成功
        Server ->> ServerConsole: 待ち受けのアドレスとトンネルの案内を表示
    else NATチェック失敗
        Server ->> ServerConsole: エラー表示
    end
    Server ->> HTTP_Relay: `127.0.0.1:HTTP_PORT`でHTTP待機

    Note over Player, ServerConsole: サーバ一覧画面
    Player ->> Client: サーバ一覧表示
    Note left of Client: 通常の接続(`_minecraft._tcp`含む)を先に試し,<br>5秒以内に接続できなければ<br>`GET /serverinfo`も試し,<br>HTTPが成功したとき<br>sugのサーバと推定.<br>NATチェックはHTTPの成功後
    par serverinfo取得とNATチェック 
        Client ->> HTTP_Relay: HTTPでserverinfoを要求 (`GET /serverinfo`)
        HTTP_Relay -->> Server: HTTPでserverinfoを要求
    and
        Client ->> STUN1: STUN要求
        Client ->> STUN2: STUN要求
    end
    STUN1 -->> Client: STUN応答
    STUN2 -->> Client: STUN応答
    Server -->> HTTP_Relay: HTTPでserverinfoを返す (`200 OK <serverinfoのJSON>`)
    HTTP_Relay -->> Client: HTTPでserverinfoを返す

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

## IP BAN

- Minecraftからは全プレイヤーが`127.0.0.1`に見えるため,そのままでは`/ban-ip`やIP BANの判定が正しく動かない
- サーバのModがプレイヤーのIPアドレスの取得を上書きし,実際のIP(UDPの送信元IP)を返す
  - requestのbodyのIPは自己申告なので使わない
  - `/ban-ip`とログイン時のBAN判定は,実際のIPに対して動く
- BANリスト(`banned-ips.json`)の形式はバニラのまま変更しない
  - Modを外しても、通常の接続に対してそのまま有効

## 制限事項と今後の機能

- IPv4のみ対応する
  - IPv6は今後の機能
- シンメトリックNATやUDPが通らない回線は非対応 (エラーにする)
- サーバアイコンは送らない (一度参加したサーバは,Minecraftが保存したアイコンが出る)
  - 初めてのサーバのアイコン表示は今後の機能
- 専用サーバだけに対応する
  - LANに公開したシングルプレイは非対応
- `server.properties`の`server-ip`を,未設定 (全アドレス) と`127.0.0.1`以外にしたサーバは非対応
- Ntfyモードではトピックを知っている人にサーバとクライアントのグローバルIPが見える
  - 避けたい場合はHTTPモードを使う.HTTPモードでは,ホスト名を知っている人にはserverinfoに入るもの (サーバのグローバルIPとポート,LANのIPとMinecraftのポート,MOTD,バージョン) が見える.クライアントのアドレスはサーバにだけ送られる
- HTTPモードのサーバには,サーバ一覧から参加する
  - 一覧でsugのサーバと推定していないホストへの直接接続,`--quickPlayMultiplayer`,転送は,通常の接続になる
  - トンネルが通常の接続 (25565番ポート) に応答しないと,一覧に出るまで5秒かかる
  - 通常のサーバに5秒以内に接続できないとき (止まっているときなど) は,ポートの無いホスト名なら,そのホストの443番ポートに`GET /serverinfo`を1回送る
  - ホストは動いていてMinecraftだけ止まっているサーバ (25565番がすぐ拒否され,443番が応答しない) では,バニラならすぐ出る「接続できません」が,`GET /serverinfo`の時間切れまで最大10秒遅れる.その間,一覧の問い合わせ用のスレッド (バニラは5本) を1本使うので,こうしたサーバが多いと他のサーバの表示も遅れる
- HTTPモードのサーバは,トンネルを通る`POST /connect`を送信元で区別できない.第三者が送り続けると,制限によって他のプレイヤーも参加できなくなることがある
- Ntfyの送信数の制限に達した場合はエラーにする
- WAN側に届いた新しいパケットを落とさないNAT (ファイアウォールの無いLinuxのルータなど) の後ろでは,参加できないことがある
  - 相手のHELLOパケットが自分のHELLOより先にNATに届くと,NATが自分に別のポートを割り当てるため
  - どちら側で起きるかは,Ntfyへのresponseの送信結果が返る速さで変わる.試した環境では約100msが境目だった
    - 速いとき: サーバのHELLOが先に届くので,クライアント側のNATで起きる
    - 遅いとき: サーバは送信結果を受け取ってからHELLOを送るので,クライアントのHELLOが先に届き,サーバ側のNATで起きる.その後の別のプレイヤーへのHELLOも変わったポートから出るので,別のプレイヤーも参加できなくなることがある
  - 対処: 両側のルータで,WAN側から届いた新しいパケットを落とすか拒否する設定にする
    - 外からルータへSSHやVPNで接続している場合は,必要なポートの許可を残す
- CGNATなどで別の家庭とグローバルIPが同じになると,LANと誤判定して接続できない
  - hole punchingへの切り替えは今後の機能
- 送信間隔の調整は行わない
  - 参加直後など送信が集中したとき,細い回線ではパケットロスが増えることがある
  - 今後の機能
- Ntfyモードではサーバ一覧に人数とpingを表示しない
- Ntfyモードでは,サーバが停止してもキャッシュが消えるまで(最大12時間)サーバ一覧に表示される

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
- FINの到達保証はしない (FINへのACKも再送もない)
  - FINが届かなかった場合は、Minecraft自体のタイムアウト(30秒)でTCP接続が閉じる
- 受信側
  - 欠落がなければ,`ACK_DELAY`を待たずにACKを1回送り,TCPに流し終えたらセッションを破棄する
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
| `CHECK_TIMEOUT` | `5s` | `COMMON` | STUNチェックのタイムアウト時間 |
| `HELLO_TIMEOUT` | `5s` | `COMMON` | HELLOパケットのタイムアウト時間 |
| `HELLO_COUNT` | `3` | `COMMON` | HELLOパケットの送信回数 |
| `RETRANSMIT_TIMEOUT` | `1s` | `COMMON` | 再送タイムアウト |
| `ACK_DELAY` | `100ms` | `COMMON` | DATAを受信してからACKパケットを送るまでの待ち時間 |
| `TOPIC` | `""` | `SERVER` | Ntfyのトピック.最大43文字.Ntfyモードで空のときは12文字の小文字英数字をランダムに生成し,設定ファイルに書く |
| `SERVER_IP` | `""` | `SERVER` | サーバのLANのIPアドレス.空のときは自動で取得する |
| `SERVERINFO_INTERVAL` | `10h` | `SERVER` | serverinfoを再送する間隔.Ntfyのキャッシュ(12時間)より短くする.HTTPモードでは返すserverinfoを更新する間隔 |
| `SUG_PORT` | `8080` | `SERVER` | UDP hole punchingに使うUDPのポート |
| `HTTP_PORT` | `8080` | `SERVER` | HTTPモードでHTTPを待ち受ける`127.0.0.1`のTCPのポート |
| `Mode` | `Ntfy` | `SERVER` | NtfyモードかHTTPモードかを切り替える(`Ntfy`/`HTTP`).大文字小文字を区別する |

