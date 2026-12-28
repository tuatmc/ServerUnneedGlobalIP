# How it works

[日本語](../ja/howtowork.md)

## Architecture

### Normal Minecraft communication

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

- The `Netty` communication between the server and the client needs a global IP address

### ServerUnneedGlobalIP communication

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

- `ServerUnneedGlobalIP` on the server and the client communicate by UDP hole punching, so no global IP address is needed
- Before connecting, they exchange the server info and each other's addresses over HTTP (signaling)
  - The server listens for HTTP on `127.0.0.1` and exposes it to the outside over https. `MODE` selects how it is exposed
    - `SRV_US` (default) : the server connects to [srv.us](https://srv.us) by SSH and exposes it with SSH port forwarding
    - `HTTP` : the user exposes it with their own tunnel, such as Cloudflare Tunnel or ngrok. `SRV_US` in the diagram is replaced by that tunnel
  - `HTTP` is a subset of `SRV_US`. The HTTP listener and the client behavior are the same
  - After the connection is made, traffic goes through neither srv.us nor the tunnel
- STUN servers are used to get the public IP address and port of the client
  - Two STUN servers are queried from the same port
  - The server uses the UDP port `SUG_PORT`
- ServerUnneedGlobalIP opens a tcp port on localhost, and Minecraft itself connects to that tcp port on localhost, so that ServerUnneedGlobalIP relays the Minecraft traffic
  - On the server, ServerUnneedGlobalIP connects to the TCP port that Minecraft listens on
    - The port number is taken from Minecraft
    - This port number is also used for `<server_lan_port>` in serverinfo
    - The port on the ServerUnneedGlobalIP side is assigned automatically by the OS for each connection
  - The TCP stream is carried in a stream of a custom UDP protocol
  - To Minecraft, it looks like it is communicating with localhost
- When the global IP of the server is the same as that of the client, the client uses server_lan and communicates over the LAN
  - Over the LAN, normal Minecraft communication is used

## State transitions

### Server

```mermaid
stateDiagram-v2
    [*] --> Check: Start
    Check --> FailedCheck: Check failed
    FailedCheck --> [*]
    Check --> Init: Check succeeded
    Init --> Idle: Initialized
    Idle --> Dispose: Exit
    Dispose --> [*]

    state Check {
        [*] --> CheckIP: IP check with two STUN servers
        CheckIP --> Failed: IP check failed
        CheckIP --> Success: IP check succeeded
    }

    state Init {
        [*] --> Listen: Listen for HTTP
        Listen --> PrepareKey: SRV_US mode
        Listen --> [*]: HTTP mode
        PrepareKey --> [*]: Start connecting to srv.us
    }

    state Idle {
        [*] --> ResolveIP: Connect request received (for each client)
        ResolveIP --> Connecting: IP resolved
        Connecting --> Connected: HELLO packet confirmed
        Connected --> [*]: Exit
        ResolveIP --> [*]: Failed to resolve IP
        Connecting --> [*]: HELLO packet not confirmed
    }
```

- If listening for HTTP or preparing the key fails, an error is shown and it ends in the same way as FailedCheck. Minecraft keeps running

In SRV_US mode, the connection to srv.us is kept in parallel with Idle.

```mermaid
stateDiagram-v2
    [*] --> Opening: Start
    Opening --> Published: Address received
    Opening --> Waiting: Failed
    Published --> Waiting: Disconnected
    Waiting --> Opening: Wait 1 to 30 seconds
    Opening --> Stopped: Host key mismatch
    Opening --> [*]: Exit
    Published --> [*]: Exit
    Waiting --> [*]: Exit
    Stopped --> [*]: Exit
```

### Client

```mermaid
stateDiagram-v2
    [*] --> Check: Start
    Check --> FailedCheck: Check failed
    FailedCheck --> [*]
    Check --> Serverinfo: Check succeeded
    Serverinfo --> Idle: Server selected
    Idle --> Dispose: Exit
    Dispose --> [*]

    state Check {
        [*] --> CheckIP: IP check with two STUN servers
        CheckIP --> Failed: IP check failed
        CheckIP --> Success: IP check succeeded
    }

    state Idle {
        [*] --> Signaling: Send IP to the server
        Signaling --> Connecting: Server IP received
        Connecting --> Connected: HELLO packet confirmed
        Connected --> [*]: Exit
        Signaling --> [*]: Failed to get the server IP
        Connecting --> [*]: HELLO packet not confirmed
    }
```

## Flow

### Server

#### Check

- Overview
  - At startup, does an IP check with two STUN servers to determine whether STUN can be used and whether the NAT is a cone NAT or a symmetric NAT
- Variables
  - `STUN1` : address of STUN server 1 (default: `stun.l.google.com:19302`)
  - `STUN2` : address of STUN server 2 (default: `stun.cloudflare.com:3478`)
  - `CHECK_TIMEOUT` : timeout of the STUN check (default: `5s`)

```mermaid
flowchart TB
    A((Start)) --> B[Send to STUN1 and 2] --> C[Get the responses of STUN1 and 2] --> D{Did STUN1 and 2 respond within CHECK_TIMEOUT?}
    D -->|Yes| E{Are the responses of STUN1 and 2 the same?}
    D -->|No| F[STUN check failed] --> G[StunConnectionFaildException] --> Z((End))
    E -->|No| J[Symmetric NAT] --> K[UnSupportedNATException] --> Z((End))
    E -->|Yes| H[Cone NAT] --> I[Success] --> Z((End))
```

#### Init

- Overview
  - Listens for HTTP on `127.0.0.1:HTTP_PORT` and answers serverinfo and connect requests
    - serverinfo is the server info shown in the server list. `GET /serverinfo` returns the following JSON in UTF-8
      - `{"server":"<server_ip>:<server_port>","server_lan":"<server_lan_ip>:<server_lan_port>","status":{...}}`
      - `status` is the same JSON that Minecraft returns for a normal query. It contains the MOTD, the player count, the names and UUIDs of the players on the server (up to 12), the version, the server icon and the mod info added by the loader
        - It is read from Minecraft on every request. Minecraft rebuilds it every 5 seconds
        - If it exceeds 32767 characters (the limit of a normal query), only the server icon is removed. If it still exceeds the limit, `status` is left out. The warning is shown only the first time
        - It is also left out when `enable-status` in `server.properties` is `false` (Minecraft 1.16 and later). If `hide-online-players` is `true` (1.18 and later), the names and UUIDs of the players are not included
      - `server` and `server_lan` are required. `status` is optional. Unknown keys are ignored
    - The LAN IP can be set with `SERVER_IP`. If it is not set, it is detected automatically
    - During Idle too, the addresses are checked with STUN and updated every `SERVERINFO_INTERVAL`
      - If this fails, a warning is shown and it is tried again the next time
  - See the sequence section for the HTTP statuses and limits
  - In SRV_US mode, it then prepares the key and connects to srv.us ("Connecting to srv.us" below)
- Variables
  - `MODE` : how to expose the server (default: `SRV_US`)
  - `HTTP_PORT` : TCP port to listen on for HTTP (default: `8080`)
  - `SERVER_IP` : LAN IP address of the server (default: `""`)
  - `SERVERINFO_INTERVAL` : interval for updating the addresses in serverinfo (default: `10m`)

```mermaid
flowchart TB
    A((Start)) --> B[Create serverinfo] --> C{Can it listen on HTTP_PORT?}
    C -->|No| E[Show an error]
    C -->|Yes| F{MODE}
    F -->|HTTP| D[Wait for connect requests]
    F -->|SRV_US| G{Can it prepare the key?}
    G -->|No| E
    G -->|Yes| H[Start connecting to srv.us] --> D
```

#### Connecting to srv.us

- Key
  - If `KEY` is set, only that file is used
  - If `KEY` is empty, the key of type `GENERATE_KEY_TYPE` in `config/ServerUnneedGlobalIP/` is used. If there is none, it is created. The path of the key used is written to `KEY`
    - The file name is `ed25519`, `ecdsa` (256 bits) or `rsa` (3072 bits). The format is that of OpenSSH, and the permissions of the private key are 0600 (except on Windows)
    - An existing key is not overwritten, because the address would be lost
  - The public key is expected at `<KEY>.pub`. If it does not match the private key, it is an error. If it does not exist, it is derived from the private key. For automatically created keys, the `.pub` file is created too
  - Keys with a passphrase cannot be used
- Connection
  - Connects by SSH to port 22 of `srv.us`. The user name is `GITHUBLAB_USER`, or `nomatch` if it is empty
  - Opens a shell channel and immediately requests forwarding from port 1 to `127.0.0.1:HTTP_PORT`
    - srv.us disconnects if there is no request within 1 second after the shell is opened
  - The address is not calculated but taken from the output of the shell. Only `https://<label>.srv.us/`, `https://<label>.gh.srv.us/` and `https://<label>.gl.srv.us/` are accepted
    - The console shows them in the order `gh`, `gl`, hash
  - With the same key, the hash address does not change
  - Whether `GITHUBLAB_USER` is correct is not checked. If the address with the name is not assigned, a warning is shown and the hash address is used
  - Forwarding accepts up to 64 connections at the same time
- Host key
  - On the first connection, it is saved to `config/ServerUnneedGlobalIP/known_hosts`. After that, only the same key is accepted
  - If it does not match, an error is shown and reconnecting stops. Listening for HTTP and relaying continue
  - srv.us does not publish the fingerprint of its host key, so on the first connection there is no way to verify that it is the real one
- Reconnection
  - If it is disconnected or cannot connect, it waits and connects again. The wait starts at 1 second and doubles up to 30 seconds. After a connection has lasted 30 seconds or more, the wait goes back to 1 second
  - It checks for a response every 10 seconds, and notices that there is no response within 20 seconds at most
  - The first connection works in the same way and does not hold up the start of Minecraft
  - A disconnection does not affect connected players. Until it is connected again, the server cannot be shown in the server list and no one can newly join

```mermaid
flowchart TB
    A((Start)) --> B[Connect to srv.us by SSH] --> C{Is the host key the same as the saved one?}
    C -->|No| D[Show an error and stop]
    C -->|Yes, or first time| E[Request forwarding to HTTP_PORT] --> F{Was an address received?}
    F -->|Yes| G[Show the address] --> H[Wait until disconnected] --> I[Show a warning]
    F -->|No| I
    I --> J[Wait 1 to 30 seconds] --> B
```

#### Idle

- Overview
  - When a connect request (`POST /connect`, called request below) arrives from a client, it is handled for each client
  - The body of the request contains the IP and port of the client as `<client_ip>` and `<client_port>`
  - Gets the public IP and port of the server with STUN and returns them in the response
    - They are returned separately from serverinfo in case the global IP has changed
  - Up to 16 requests are accepted at the same time while connections are being established, and any more are rejected (players being relayed are not counted)
  - A request whose `<client_ip>` is not a global unicast IPv4 address is rejected without returning the address or sending HELLO packets. This prevents a third party who knows the host name from making the server send HELLO packets to the LAN or to unrelated destinations
    - The rejected ranges are private (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`), CGNAT (`100.64.0.0/10`), loopback, link-local, multicast, `0.0.0.0/8`, `240.0.0.0/4` (including broadcast), and the IANA special-purpose ranges such as those for documentation. STUN returns the address outside the NAT, so a correct client never sends these
    - For a client on the same LAN too, `<client_ip>` is the global IP (the same as that of the server), so it is accepted. The LAN address is used only by the client, from `server_lan` in serverinfo. The server does not use a LAN address from a request
    - A rejection is logged as a connection failure (from Minecraft 1.20.2, with the address only when `log-ips` in `server.properties` is `true`)
  - A request whose `<client_port>` is 0 is rejected as malformed, without logging
- Variables
  - `HELLO_TIMEOUT` : timeout of the HELLO packet (default: `5s`)
  - `HELLO_COUNT` : number of HELLO packets to send (default: `3`)

```mermaid
flowchart TB
    A((request received)) --> B{Can the body be read?}
    B -->|No| C[Return an error]
    B -->|Yes| J{Is client_ip a global IPv4 address?}
    J -->|No| C
    J -->|Yes| D[Get the public IP and port of the server with STUN] --> E[Return them in the response] --> F[Send HELLO packets to the IP and port of the client in the request] --> G{Wait for a HELLO packet in reply}
    G -->|Yes| H[Connected to the client]
    G -->|No| I[Connection failed]
```

### Client

#### Check

- Overview
  - At startup, does an IP check with two STUN servers to determine whether STUN can be used and whether the NAT is a cone NAT or a symmetric NAT
- Variables
  - `STUN1` : address of STUN server 1 (default: `stun.l.google.com:19302`)
  - `STUN2` : address of STUN server 2 (default: `stun.cloudflare.com:3478`)
  - `CHECK_TIMEOUT` : timeout of the STUN check (default: `5s`)

```mermaid
flowchart TB
    A((Start)) --> B[Send to STUN1 and 2] --> C[Get the responses of STUN1 and 2] --> D{Did STUN1 and 2 respond within CHECK_TIMEOUT?}
    D -->|Yes| E{Are the responses of STUN1 and 2 the same?}
    D -->|No| F[STUN check failed] --> G[StunConnectionFaildException] --> Z((End))
    E -->|No| J[Symmetric NAT] --> K[UnSupportedNATException] --> Z((End))
    E -->|Yes| H[Cone NAT] --> I[Success] --> Z((End))
```

#### Serverinfo

- Overview
  - If the server address is a host name without a port and a normal connection could not be made, gets serverinfo from `https://<host name>/serverinfo`
    - `status` is passed to the same code that Minecraft uses to handle the response to a normal query. Except for the ping, the result looks the same as for a normal connection to the same server
      - The ping icon is hidden with a mixin. Not every Forge for 1.7.10 to 1.16.1 ships Mixin, so there the icon shows how long the answer over https took
      - The player count, the player names shown when hovering over it, the MOTD and the server icon are shown
      - If `protocol` differs, the version name in red and the incompatible icon are shown instead of the player count
      - For mod compatibility, only what the loader shows in the normal list is shown. This mod does not judge it (see the table below)
    - If `status` is missing or cannot be read, the player count is shown as `???`. Joining is still possible
    - If serverinfo cannot be obtained, the result of the normal connection is shown as it is
    - A failed NAT check is shown in red at the player count. The text shown when hovering lists the reason, the player count and the player names, in this order
      - If `protocol` differs too, the version name in red takes priority
    - For the server list, the results of getting serverinfo and of the NAT check are reused for 10 seconds after they finish, including failures
      - They are reused only for showing the list. The NAT check for connecting is done every time
    - The name in the server list is the one the player gave it

| Loader and Minecraft | Mod info in `status` | Shown in the list |
| --- | --- | --- |
| Forge up to 1.21.1 | List of mods and their versions | A compatible or incompatible mark, and an explanation when hovering over it |
| Forge from 1.21.3 | The same | Only the explanation. Forge does not draw the mark |
| NeoForge 1.20.1 to 1.20.4, before 20.4.70-beta | The same | The mark and the explanation |
| NeoForge from 20.4.70-beta | Only that mods are installed | Nothing |
| Fabric before 26.3 | None | Nothing |
| Fabric from 26.3 | Mods that declare a compatibility check | The version name in red and the incompatible icon when a mod declared as required does not match |

```mermaid
flowchart TB
    A((Open the server list)) --> B{Can a normal connection be made?}
    B -->|Yes| F[Handle as a normal server]
    B -->|No| C{Did GET /serverinfo succeed?}
    C -->|Yes| D[Show the server info in the server list]
    C -->|No| F
```

#### Idle

- Overview
  - To connect to the server, sends its own IP and port with `POST /connect` and receives the IP and port of the server in the response
- Variables
  - `HELLO_TIMEOUT` : timeout of the HELLO packet (default: `5s`)
  - `HELLO_COUNT` : number of HELLO packets to send (default: `3`)

```mermaid
flowchart TB
    A((Connect to the server)) --> B[Send POST /connect] --> D{Was a response received?}
    D -->|Yes| E[Get the IP and port of the server from the response] --> F[Send HELLO packets to the IP and port of the server] --> G{Wait for a HELLO packet in reply}
    G -->|Yes| H[Connected to the server]
    G -->|No| I[Connection failed]
    D -->|No| J[Connection failed]
```

## Sequence

- Exposing the server
  - The server listens for HTTP on `127.0.0.1:HTTP_PORT`
  - SRV_US mode: the server connects to srv.us to expose it, and prints the received address to the console
  - HTTP mode: the user exposes this address over https with a tunnel such as Cloudflare Tunnel or ngrok
    - At startup, the console shows the address it listens on, and a message that asks the user to tell players the host name exposed by the tunnel
- Communication (the same in both modes)
  - `HTTP_Relay` in the diagram is srv.us in SRV_US mode and the user's tunnel in HTTP mode
  - The server address that the Player enters is the exposed host name (without a port)
    - The client converts the host name to lowercase before using it
    - On 26.4 and later, values to pass to the Minecraft server can be added, as in `<ID>@<host name>?<key>=<value>`. They are passed on as they are when joining. Only the ID is used over HTTP ("Connection ID" below)
    - The client queries `https://<host name>/` (port 443). The certificate is verified as in normal https. Redirects are not followed
    - The SRV record of `_minecraft._tcp` is used only for normal connections, not for the HTTP destination
  - In the server list, HTTP is tried only for host names without a port (not for IP addresses), when a normal connection could not be made
    - The normal connection (including `_minecraft._tcp`) starts first. If it connects within 5 seconds, the server is treated as a normal server and no HTTP is sent
    - If it could not connect, or is still connecting after 5 seconds, `GET /serverinfo` is sent. If this succeeds, the server is assumed to be a server with this mod. If it fails, the result of the normal connection is shown as it is
    - It is not sent to a host whose own name cannot be resolved
    - If only the name in the SRV record of the host cannot be resolved, `GET /serverinfo` is sent at once. If it fails too, "Can't resolve hostname" is shown
    - The NAT check (STUN) starts after `GET /serverinfo` succeeds, so that STUN is not queried for a host that may not be a server with this mod
    - Everything except the ping is shown as for a normal server. The result is reused for 10 seconds
  - When connecting, this mod is used only for hosts that the server list assumed to be servers with this mod. Normal connections are used for all others
    - An address with a port (including `:25565`) is treated as a normal server in both the list and the connection, even if the host name is the same
    - A transfer (1.20.5 and later) destination always has a port, so if it is `25565`, it is treated as having none
  - `GET /serverinfo`: returns the serverinfo JSON with `200`
  - `POST /connect`: the body is `{"client_ip":"<client_ip>","client_port":"<client_port>"}`, with the values from the NAT check (STUN) done for each connection. The response is `200` with `{"server_ip":"<server_ip>","server_port":"<server_port>"}`
    - The server looks up its global address with STUN before it responds. If it cannot respond within `CHECK_TIMEOUT` + 5 seconds, it returns `503`
    - If `client_ip` is not a global unicast IPv4 address, it returns `429` without sending HELLO packets
    - The client waits for 30 seconds, or for `CHECK_TIMEOUT` + 10 seconds if that is longer. For `GET /serverinfo`, it waits 10 seconds. It reads up to 128KiB of the response body
  - Every body is JSON in UTF-8. The body of an error is `{"error":"<reason>"}`
  - There are 32 response threads. Up to 32 requests can wait for a thread, and connections beyond that are closed immediately
  - The time that one request can use a thread is 5 seconds until the request has been read, and for `POST /connect`, `CHECK_TIMEOUT` + 10 seconds after that. The connection is then closed (so that a partial header or a body that never arrives cannot occupy a thread)
  - The source IP cannot be used, because requests go through srv.us or the tunnel. `POST /connect` does not distinguish sources, and accepts 16 requests in a row and then one every 5 seconds

| Status | Meaning |
| --- | --- |
| `200` | Success |
| `400` | The body of `POST /connect` cannot be read (including when `client_port` is 0) |
| `404` | The path does not exist, or the request was rejected by the connection ID |
| `405` | Wrong method |
| `413` | The body exceeded 1024 bytes |
| `429` | The rate limit was reached (with `Retry-After`), or there are more than 16 requests whose connections are being established, or a request from the same client (IP and port) is being processed or the client is connected, or `client_ip` is not a global unicast IPv4 address |
| `503` | The server could not return its address |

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

    Note over STUN1, ServerConsole: Server startup
    ServerConsole ->> Server: Start the server
    Server ->> STUN1: STUN request
    Server ->> STUN2: STUN request
    STUN1 -->> Server: STUN response
    STUN2 -->> Server: STUN response
    opt NAT check failed
        Server ->> ServerConsole: Show an error and stop
    end
    Server ->> Server: Listen for HTTP on `127.0.0.1:HTTP_PORT`
    alt SRV_US mode
        Server ->> HTTP_Relay: Connect by SSH and request forwarding to HTTP_PORT
        HTTP_Relay -->> Server: Address (such as `<hash>.srv.us`)
        Server ->> ServerConsole: Show the server address
    else HTTP mode
        Server ->> ServerConsole: Show the listening address and how to use a tunnel
        Note over HTTP_Relay, ServerConsole: The user exposes it with a tunnel
    end

    Note over Player, ServerConsole: Server list screen
    Player ->> Client: Open the server list
    Note left of Client: Try a normal connection first<br>(including `_minecraft._tcp`).<br>If it does not connect within 5 seconds,<br>also try `GET /serverinfo`.<br>If HTTP succeeds,<br>assume a server with this mod.<br>The NAT check comes after HTTP succeeds
    Client ->> HTTP_Relay: Request serverinfo over HTTP (`GET /serverinfo`)
    HTTP_Relay -->> Server: Request serverinfo over HTTP
    Server -->> HTTP_Relay: Return serverinfo over HTTP (`200 OK <serverinfo JSON>`)
    HTTP_Relay -->> Client: Return serverinfo over HTTP
    Client ->> STUN1: STUN request
    Client ->> STUN2: STUN request
    STUN1 -->> Client: STUN response
    STUN2 -->> Client: STUN response

    Note over Player, Server: Connecting to the server
    Player ->> Client: Choose to connect to the server
    Client ->> Player: Show that the connection is being checked
    Client ->> STUN1: STUN request
    Client ->> STUN2: STUN request
    STUN1 -->> Client: STUN response
    STUN2 -->> Client: STUN response
    alt NAT check succeeded
        Client ->> Player: Show that it is connecting to the server
    else NAT check failed
        Client ->> Player: Show that it cannot connect because the NAT is not a cone NAT
    end
    Client ->> HTTP_Relay: Connect request to the server over HTTP (`POST /connect {"client_ip":"<client_ip>","client_port":"<client_port>"}`)
    HTTP_Relay -->> Server: Connect request to the server over HTTP
    Server -->> STUN1: STUN request
    Server -->> STUN2: STUN request
    STUN1 -->> Server: STUN response
    STUN2 -->> Server: STUN response
    Server -->> HTTP_Relay: Connect response over HTTP (`200 OK {"server_ip":"<server_ip>","server_port":"<server_port>"}`)
    HTTP_Relay -->> Client: Connect response over HTTP
    Client <<->> Server: Send HELLO packets
    Client <<->> Server: Start the connection
```

## Connection ID

- On 26.4 and later, a server with comma-separated IDs in `allowed-connection-ids` of `server.properties` answers only those who send one of the IDs
- The client adds the ID in the address to the query of both `GET /serverinfo` and `POST /connect` as `?_id=<ID>`
  - The ID is given as `<ID>@<host name>` or `<host name>?_id=<ID>`. Minecraft reads both as the same ID
  - The form and encoding (`application/x-www-form-urlencoded`, UTF-8) are the same as what Minecraft sends to the server in a normal connection
  - Clients on 26.3 and earlier cannot add an ID
- The server checks the ID before any other processing. For those it rejects, it returns neither the global IP nor `status`, and it neither queries STUN nor sends HELLO packets. They are not counted toward the rate limit either
  - The criteria are the same as for a normal connection, and the comparison uses Minecraft's method. Only exact matches (case-sensitive) are accepted. If `allowed-connection-ids` is empty, everything is accepted
  - The query is also read in the same way as in Minecraft. If there is more than one `_id`, the last one is used. Other keys are ignored
  - A rejection returns the same `404` as for subpaths such as `/serverinfo/x`. It does not tell that an ID is needed. The `404` for unregistered paths (`/foo`, `/`) is different because it is the standard HTML of the JDK. In a normal connection too, Minecraft disconnects without sending a reason
- When rejected, the client assumes that it is not a server with this mod and shows the result of the normal connection ("Can't connect to server")
  - Even for the same host, entries with different IDs are queried as different servers, and their results are not shared
- Neither the client nor the server logs the ID. Minecraft and the loaders may log addresses in the list including the ID

## IP ban

- To Minecraft, all players appear to be `127.0.0.1`, so without a change `/ban-ip` and the IP ban check do not work correctly
- The mod on the server overrides how the IP address of a player is obtained, and returns the real IP (the source IP of UDP)
  - The IP in the body of the request is not used, because it is self-reported
  - `/ban-ip` and the ban check at login work on the real IP
  - The real IP is kept until Minecraft closes the connection, so a slow server also sees it for a player who already left
- The format of the ban list (`banned-ips.json`) is not changed from vanilla
  - Even if the mod is removed, it stays effective for normal connections

## Limitations and future features

- Only IPv4 is supported
  - IPv6 is a future feature
- Symmetric NATs and networks that do not pass UDP are not supported (they result in an error)
- Only dedicated servers are supported
  - Singleplayer worlds opened to LAN are not supported
- Servers whose `server-ip` in `server.properties` is anything other than unset (all addresses) or `127.0.0.1` are not supported
- What serverinfo contains (the global IP and port of the server, the LAN IP and Minecraft port, and the contents of `status`) is visible to anyone who knows the host name
  - It is also visible to the operator of srv.us or the tunnel
  - On a server with `allowed-connection-ids` set, it is visible only to those who also know an ID
  - The address of the client and the connection ID are visible to the server and to the operator of srv.us or the tunnel
- In SRV_US mode, the host name can be kept secret only if the automatically created key is not registered anywhere and the `.pub` file is not given to anyone
  - The hash host name can be calculated from the public key. Anyone can read public keys registered on GitHub or GitLab
  - `<user name>.gh.srv.us` and `<user name>-1.gl.srv.us` can be guessed
- Use one key for only one server. If there are two connections with the same key, srv.us sends requests to one of them at random
- If a GitLab user name contains `.` or `_`, the host name with the name cannot be used
- Players join a server from the server list
  - Direct connections to hosts that the list has not assumed to be servers with this mod, `--quickPlayMultiplayer` (`--server` before 1.20) and transfers use a normal connection
  - srv.us does not respond to normal connections (port 25565), so it takes 5 seconds or more until the server appears in the list. The same applies to tunnels that do not respond
  - If the server is not connected to srv.us, "Can't connect to server" appears after the normal connection times out (30 seconds)
  - If a normal server cannot be connected to within 5 seconds (for example because it is stopped) and its address is a host name without a port, one `GET /serverinfo` is sent to port 443 of that host
  - If the host is running and only Minecraft is stopped (port 25565 refuses immediately and port 443 does not respond), "Can't connect to server", which vanilla shows immediately, is delayed by up to 10 seconds until `GET /serverinfo` times out. Meanwhile, one of the threads for queries of the list (5 in vanilla) is in use, so if there are many such servers, other servers are shown later too
- The server cannot distinguish the sources of `POST /connect`, which go through srv.us or the tunnel. If a third party keeps sending them, other players may become unable to join because of the limit
- Joining may fail behind a NAT that does not drop new packets arriving on the WAN side (such as a Linux router without a firewall)
  - This is because, if the HELLO packet from the peer reaches the NAT before the HELLO from this side, the NAT assigns a different port to this side
  - The server sends HELLO right after it returns the response, so HELLO arrives before the response that goes through srv.us or the tunnel, and this happens at the NAT on the client side. It does not happen if the response arrives first
  - What to do: set the router on the client side to drop or reject new packets arriving on the WAN side
    - If the router is accessed from outside with SSH or VPN, keep the needed ports allowed
- If CGNAT or similar gives the same global IP as another household, it is wrongly judged to be on the same LAN and cannot connect
  - Switching to hole punching is a future feature
- The sending interval is not adjusted
  - When sending is concentrated, such as right after joining, packet loss may increase on a low-bandwidth network
  - This is a future feature
- The ping is not shown in the server list. On Forge 1.7.10 to 1.16.1, the icon shows how long the answer over https took

## Protocol

- Sessions are managed by UDP IP address and port number, so no session ID is needed
  - A single session is assumed
- The length of the payload is known from the UDP header
- Congestion control is not needed
  - Game traffic puts real time first
  - Minecraft traffic is only a few mbps, so with congestion control it would always be app-limited
  - If the network is bad, the game cannot be played over TCP in the first place
  - So there is no need for congestion control
- Window control is not needed either
  - Because it is always app-limited
- Keep-alive is not needed
  - Because Minecraft always communicates

### Retransmission

- Variables
  - `RETRANSMIT_TIMEOUT` : retransmission timeout (default: `1s`)
  - `ACK_DELAY` : wait from receiving DATA until sending an ACK packet (default: `100ms`)
- seqnum is a byte position in the stream (which byte the start of the payload of that DATA is)
  - It is 32bit, so it wraps around at 4GiB. Values are compared by their difference
- acknum is the byte position to receive next (it tells how far data has been received without a gap)
  - DATA always carries acknum
    - While both sides are sending DATA, no ACK packets are needed
- Receiver
  - If DATA with a later seqnum arrives, it is kept instead of discarded, and passed to TCP together once the gap is filled
  - While there is a gap (while later DATA is being kept, or the seqnum of FIN has not been reached), it notifies the peer by setting the GAP flag on the DATA and ACK packets it sends
    - Detecting a gap alone does not send an ACK packet
  - An ACK packet is sent only when it did not send its own DATA within `ACK_DELAY` after receiving DATA or a FIN with a gap
    - See the disconnection section for the ACK to a FIN without a gap
    - Without an ACK while there is no DATA to send, the peer would retransmit needlessly at `RETRANSMIT_TIMEOUT`
- Sender
  - When it receives a packet with the GAP flag, it retransmits the DATA at the position of acknum without waiting for `RETRANSMIT_TIMEOUT`
    - It retransmits without waiting only once for the same seqnum
    - It does not retransmit just because acknum has not advanced (because it cannot tell whether the data was lost or just has not arrived yet)
  - DATA that is not ACKed within `RETRANSMIT_TIMEOUT` is retransmitted
    - In this case, the first DATA that has not been ACKed is always sent first, even if its `RETRANSMIT_TIMEOUT` has not passed

### Disconnection

- FIN is sent after all the DATA to send has been sent (without waiting for ACKs)
- The seqnum of FIN is the byte position after the last DATA
  - The receiver can notice a gap in the DATA just before it by comparing it with acknum
- Delivery of FIN is not guaranteed (there is no retransmission of FIN or of the ACK to FIN)
  - If FIN does not arrive, the TCP connection closes by Minecraft's own timeout (30 seconds)
- Receiver
  - If there is no gap, it sends one ACK without waiting for `ACK_DELAY`, and discards the session once everything has been passed to TCP and Minecraft has closed its side
  - If there is a gap, it notifies the peer with the GAP flag and waits for retransmission
    - After 5 times `RETRANSMIT_TIMEOUT`, it passes only what was received without a gap to TCP, discards the session and logs a warning
  - If it has already sent FIN too, it discards the session without waiting
- Sender
  - When the TCP connection on localhost closes, it sends the remaining DATA and FIN
  - It discards the session when there is no un-ACKed DATA left, or when 5 times `RETRANSMIT_TIMEOUT` has passed since sending FIN
    - Until then, it continues to retransmit and to send ACKs. DATA that arrives is discarded
  - If un-ACKed data stays at the limit (8MiB) and acknum does not advance for 30 seconds, it sends one FIN and discards the session (after FIN has been sent, the rule of 5 times `RETRANSMIT_TIMEOUT` since sending FIN applies)

### Packet structure

- It can be parsed with the DatagramPacket class of java
- It is inside the body of UDP
- magicnum is always `0xabcd`
- The upper byte of cmd is for flags
  - `0x01` PROBE : Path MTU probe (DATAANDPROBE)
  - `0x02` GAP : the receiver has a gap (can be set on DATA, DATAANDPROBE and ACK)

#### HELLO

```
0                   2                   4
+-------------------+-------------------+
| magicnum          | cmd(hello) 0x0000 |
+-------------------+-------------------+

```

#### DATA

- The payload size is chosen to fit exactly in the Path MTU
  - It starts with a payload of 1200 bytes, and DATAANDPROBE is used to find the size
  - It is sent with the DF bit set (because the size cannot be found if packets are fragmented along the route)
  - The core for Java 8 always sends at most 1200 bytes, without DATAANDPROBE and without setting the DF bit, but it accepts DATAANDPROBE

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

- Probes while sending DATA to find the MTU
- The Path MTU is found by adjusting the size of the payload
  - A payload larger than the confirmed size (1200 bytes at first) is sent with DATAANDPROBE
  - When it is ACKed, that size is confirmed and later DATA is sent with that size
  - When it is dropped (when it needs retransmission), the confirmed size is judged to be the Path MTU and probing ends
    - The contents of the dropped DATAANDPROBE are split into the confirmed size and retransmitted with DATA
  - The upper limit is the size that fits in the MTU of its own interface
  - Packet loss during probing has little effect, so it is left as it is
- The receiver treats it the same as DATA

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

- Sent only when there is no DATA to return (see the retransmission section)

```
0                   2                   4
+-------------------+-------------------+
| magicnum          | cmd(ack) 0x0002   |
+-------------------+-------------------+
| acknum                                |
+---------------------------------------+
```

#### FIN

- Exactly 8 bytes. GAP and PROBE cannot be set
- seqnum is the total number of bytes sent (0 if no DATA was sent). FIN itself does not consume a single byte

```
0                   2                   4
+-------------------+-------------------+
| magicnum          | cmd(fin) 0x0003   |
+-------------------+-------------------+
| seqnum                                |
+---------------------------------------+
```

## Config

- See [development.md](development.md#config) for how the config is read and where the files are
- Types
  - `CLIENT` : client only
  - `COMMON` : both server and client
  - `SERVER` : server only

| Name | Default | Type | Description |
| --- | --- | --- | --- |
| `STUN1` | `stun.l.google.com:19302` | `COMMON` | Address of STUN server 1 |
| `STUN2` | `stun.cloudflare.com:3478` | `COMMON` | Address of STUN server 2 |
| `CHECK_TIMEOUT` | `5s` | `COMMON` | Timeout of the STUN check. If the server uses more than `20s`, the clients should use the same value |
| `HELLO_TIMEOUT` | `5s` | `COMMON` | Timeout of the HELLO packet |
| `HELLO_COUNT` | `3` | `COMMON` | Number of HELLO packets to send |
| `RETRANSMIT_TIMEOUT` | `1s` | `COMMON` | Retransmission timeout |
| `ACK_DELAY` | `100ms` | `COMMON` | Wait from receiving DATA until sending an ACK packet |
| `SERVER_IP` | `""` | `SERVER` | LAN IP address of the server. If empty, it is detected automatically |
| `SERVERINFO_INTERVAL` | `10m` | `SERVER` | Interval for updating the addresses in serverinfo |
| `SUG_PORT` | `8080` | `SERVER` | UDP port used for UDP hole punching |
| `HTTP_PORT` | `8080` | `SERVER` | TCP port of `127.0.0.1` to listen on for HTTP |
| `MODE` | `SRV_US` | `SERVER` | How to expose the server. `SRV_US` or `HTTP`. Case-sensitive |
| `KEY` | `""` | `SERVER` | SSH private key file used in `SRV_US` mode. A relative path starts from the server directory. The separator is `/`. If empty, the key in `./config/ServerUnneedGlobalIP/` is used (created if there is none), and its path is written here |
| `GITHUBLAB_USER` | `""` | `SERVER` | GitHub or GitLab user name where the public key of `KEY` is registered. May be empty |
| `GENERATE_KEY_TYPE` | `ED25519` (`ECDSA` in jars for 1.20.4 and earlier) | `SERVER` | Type of the key to use when `KEY` is empty (created if there is none). `ED25519` (Minecraft 1.17 and later), `ECDSA` or `RSA`. Case-sensitive |
