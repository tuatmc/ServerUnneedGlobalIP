# How to use

[日本語](../ja/usage.md)

ServerUnneedGlobalIP is a mod that lets players join a Minecraft server without a global IP address or port forwarding.
The server and the players communicate directly by UDP hole punching.
See [howtowork.md](howtowork.md) for how it works.

## Choose the jar

Go to the table of your loader ([Forge](#forge), [NeoForge](#neoforge), [Fabric](#fabric)) and find your Minecraft version. The file name of the jar is in the last column.

- `<version>` is the version of this mod, such as `1.0.0`. It can differ between the jars. Use the newest one
- `.x` means every release that starts with that number. Example: 26.1.x is 26.1, 26.1.1 and 26.1.2
- The jar in the last row of each table has no upper limit. It may also start on Minecraft versions newer than those it was tested with. If it does not work there, wait for a new jar
- Your loader must be the minimum version or newer. Betas count too
- The server and the players each need the jar for their own loader and Minecraft version
- No other Java is needed than the one for your Minecraft version
- Not supported: Minecraft versions that are not in the table, snapshots, and singleplayer worlds opened to LAN

### Forge

| Minecraft | Minimum Forge | Jar |
| --- | --- | --- |
| 1.7.10 | 10.13.2.1300 | `serverunneedglobalip-1.7.10-<version>-forge.jar` |
| 1.8 – 1.8.9 | 11.14.0.1296 | `serverunneedglobalip-1.8-<version>-forge.jar` |
| 1.9 – 1.12.2 | 12.16.0.1766 | `serverunneedglobalip-1.9-<version>-forge.jar` |
| 1.13.2 | 25.0.107 | `serverunneedglobalip-1.13.2-<version>-forge.jar` |
| 1.14.2 – 1.15.2 | 26.0.13 | `serverunneedglobalip-1.14.2-<version>-forge.jar` |
| 1.16.1 | 32.0.19 | `serverunneedglobalip-1.16.1-<version>-forge.jar` |
| 1.16.2 – 1.16.5 | 33.0.2 | `serverunneedglobalip-1.16.2-<version>-forge.jar` |
| 1.17.1 | 37.0.59 | `serverunneedglobalip-1.17.1-<version>-forge.jar` |
| 1.18 – 1.18.2 | 38.0.6 | `serverunneedglobalip-1.18-<version>-forge.jar` |
| 1.19 – 1.19.2 | 41.0.1 | `serverunneedglobalip-1.19-<version>-forge.jar` |
| 1.19.3 | 44.0.0 | `serverunneedglobalip-1.19.3-<version>-forge.jar` |
| 1.19.4 | 45.0.0 | `serverunneedglobalip-1.19.4-<version>-forge.jar` |
| 1.20 – 1.20.1 | 46.0.1 | `serverunneedglobalip-1.20-<version>-forge.jar` |
| 1.20.2 – 1.20.4 | 48.0.0 | `serverunneedglobalip-1.20.2-<version>-forge.jar` |
| 1.20.6 – 1.21.5 | 50.0.0 | `serverunneedglobalip-1.20.6-<version>-forge.jar` |
| 1.21.6 – 1.21.10 | 56.0.0 | `serverunneedglobalip-1.21.6-<version>-forge.jar` |
| 1.21.11 – 26.1.x | 61.0.0 | `serverunneedglobalip-1.21.11-<version>-forge.jar` |
| 26.2 – 26.3.x | 65.0.0 | `serverunneedglobalip-26.2-<version>-forge.jar` |
| 26.4 and later | 67.0.4 | `serverunneedglobalip-26.4-<version>-forge.jar` |

### NeoForge

| Minecraft | Minimum NeoForge | Jar |
| --- | --- | --- |
| 1.20.1 | 47.1.60 | `serverunneedglobalip-1.20-<version>-forge.jar` |
| 1.20.2 – 1.20.4 | 20.2.21-beta | `serverunneedglobalip-1.20.2-<version>-neoforge.jar` |
| 1.20.5 – 1.20.6 | 20.5.0-beta | `serverunneedglobalip-1.20.5-<version>-neoforge.jar` |
| 1.21 – 1.21.10 | 21.0.82-beta | `serverunneedglobalip-1.21-<version>-neoforge.jar` |
| 1.21.11 – 26.1.x | 21.11.0-beta | `serverunneedglobalip-1.21.11-<version>-neoforge.jar` |
| 26.2 – 26.3.x | 26.2.0.0-beta | `serverunneedglobalip-26.2-<version>-neoforge.jar` |
| 26.4 and later | 26.4.0.0-beta | `serverunneedglobalip-26.4-<version>-neoforge.jar` |

- NeoForge for 1.20.1 uses the Forge jar

### Fabric

| Minecraft | Minimum Fabric Loader | Minimum Fabric API | Jar |
| --- | --- | --- | --- |
| 1.14 – 1.15.2 | 0.12.0 | 0.2.7+build.127 | `serverunneedglobalip-1.14-<version>-fabric.jar` |
| 1.16 – 1.16.1 | 0.11.0 | 0.14.0+build.371-1.16 | `serverunneedglobalip-1.16-<version>-fabric.jar` |
| 1.16.2 – 1.16.5 | 0.11.0 | 0.17.2+build.396-1.16 | `serverunneedglobalip-1.16.2-<version>-fabric.jar` |
| 1.17 – 1.18.2 | 0.11.3 | 0.34.9+1.17 | `serverunneedglobalip-1.17-<version>-fabric.jar` |
| 1.19 – 1.19.2 | 0.14.6 | 0.55.1+1.19 | `serverunneedglobalip-1.19-<version>-fabric.jar` |
| 1.19.3 | 0.14.10 | 0.68.1+1.19.3 | `serverunneedglobalip-1.19.3-<version>-fabric.jar` |
| 1.19.4 | 0.14.14 | 0.75.3+1.19.4 | `serverunneedglobalip-1.19.4-<version>-fabric.jar` |
| 1.20 – 1.20.1 | 0.14.21 | 0.83.0+1.20 | `serverunneedglobalip-1.20-<version>-fabric.jar` |
| 1.20.2 – 1.20.4 | 0.14.22 | 0.89.0+1.20.2 | `serverunneedglobalip-1.20.2-<version>-fabric.jar` |
| 1.20.5 – 1.21.10 | 0.15.10 | 0.97.5+1.20.5 | `serverunneedglobalip-1.20.5-<version>-fabric.jar` |
| 1.21.11 | 0.17.3 | 0.139.4+1.21.11 | `serverunneedglobalip-1.21.11-<version>-fabric.jar` |
| 26.1.x | 0.18.4 | 0.144.0+26.1 | `serverunneedglobalip-26.1-<version>-fabric.jar` |
| 26.2 – 26.3.x | 0.18.4 | 0.152.1+26.2 | `serverunneedglobalip-26.2-<version>-fabric.jar` |
| 26.4 and later | 0.20.0 | 0.169.2+26.4 | `serverunneedglobalip-26.4-<version>-fabric.jar` |

- Put [Fabric API](https://modrinth.com/mod/fabric-api) in the `mods` folder too. Use one that is made for your Minecraft version
  - On 1.14 – 1.15.2, check this yourself. Fabric does not always stop you from using one for another version, such as another 1.14.x

### Differences between Minecraft versions

The mod works in the same way on every version. These are the main differences.

| Minecraft | Difference |
| --- | --- |
| 1.7.10 – 1.16.1 on Forge | The ping icon of a server with this mod shows how long the answer over https took. On the others, there is no ping icon |
| Before 1.16 | The server always gives out its info for the server list, because `enable-status` does not exist |
| Before 1.17 | `ED25519` keys cannot be used |
| Before 1.18 | The names of the players on the server cannot be hidden, because `hide-online-players` does not exist |
| Before 1.20.2 | The console always shows the address of a player who could not connect, because `log-ips` does not exist |
| 1.20.4 and earlier | The key that is created automatically is `ECDSA`. From 1.20.5, it is `ED25519` |
| 26.3 and later | New servers have the whitelist turned on |
| 26.4 and later | Only people who know an ID can join, if you set `allowed-connection-ids` |

## Installation

| Where | Needed? |
| --- | --- |
| Server | Yes |
| Players who join | Yes, to join through this mod |

- Put the jar in the `mods` folder of both the server and the client
- If only the client has the mod, it can still join normal servers as before
- If only the server has the mod, players without the mod cannot join with the address described below

## Before you start

In SRV_US mode, the default, the server connects to [srv.us](https://srv.us) automatically when it starts, and exposes the server info over https.
Use this mod only if you understand and accept the following.

- The global IP of the server is visible to anyone who knows the server address and to the operator of srv.us
- The global IP of each player is visible to the server and to the operator of srv.us. Tell the players this too
- The names and UUIDs of the players on the server are visible to anyone who knows the server address and to the operator of srv.us. On Minecraft 1.18 and later, set `hide-online-players` in `server.properties` to `true` to hide them
- srv.us is a free service run by a third party that has nothing to do with this mod. Follow what its [official page](https://srv.us) says
  - It may go down. If you use it too much, you may be asked to share the cost
  - The source IP and port, the SSH user name and key, connections and the amount of traffic are logged for up to 1 day. srv.us states that the content of the traffic is not logged
  - When abuse is reported, the operator may access what you expose

If you do not accept this, use another service with [HTTP mode](#getting-started-with-http-mode). Change `MODE` before you start the server.
See "[Privacy](#privacy)" for what else is visible.

## Getting started

The server and the players exchange game traffic directly. srv.us is used only to tell each side the address of the other.

### For the server owner

1. Install the mod and start the server. No setup is needed. The console shows lines like these

```
Saved the srv.us host key. <key type> SHA256:... (...)
[ServerUnneedGlobalIP] Server address: <random characters>.srv.us
[ServerUnneedGlobalIP] Ready. Players can join with the server address above
```

2. Give the address shown after `Server address` (the server address) only to the players who join

- Line 1 means that the host key of srv.us was saved. It appears only on the first connection
- Line 3 means that the server is ready and players can join with the address above
- Port forwarding is not needed. Outgoing traffic uses TCP port 22 (srv.us) and UDP
- The address stays the same after a restart, and after an update of Minecraft if you keep the `config` folder
- If the connection to srv.us is lost, the mod reconnects automatically. Players in the game are not disconnected
- On Minecraft 26.3 and later, newly created servers have the whitelist turned on. Add players with `/whitelist add <player name>`
- If the server has IDs in `allowed-connection-ids` (Minecraft 26.4 and later), players join with `<ID>@<server address>`. People who do not know an ID can neither join nor see the info in the server list
  - See "[Privacy](#privacy)" for who can see the ID
- Leave `server-ip` in `server.properties` empty or set it to `127.0.0.1`. The mod does not start with any other value
- For the icon in the server list, put `server-icon.png` (64x64, up to about 23KB) in the server directory, as on a normal server. On Forge, the more mods you have, the smaller the size limit

### For players

1. On the multiplayer screen, choose "Add Server" and enter the address you were given as it is. Do not add a port
2. Wait until the MOTD appears in the server list. It takes 5 seconds or more
3. Select the server in the list and join

- Join after the list shows that it is a server with this mod. If you join earlier, a normal connection is used and it fails
- The list shows everything except the ping as for a normal server. On Forge for 1.7.10 to 1.16.1, the ping icon shows how long the answer over https took. Hover over the player count to see the names of the players on the server
- Even if you press "Refresh", the player count may be up to about 15 seconds old
- If the player count is `???`, the server does not give out its info. You can still join
- For mod compatibility, the list shows only what your loader shows in the normal list. Some loaders show nothing (see the table in [howtowork.md](howtowork.md#serverinfo))
- If the player count shows "NAT check failed" in red, you cannot join from your network (see "Common errors" below)
- If the server is stopped, "Can't connect to server" appears after about 30 seconds
- If you open a screen such as "Add Server" while waiting, the moving ping icon may remain. Press "Refresh" to fix it

## Address and key

The address is determined by an SSH key. The key is created automatically on the first start, and its path is written to `KEY` in the config.

| File (`config/ServerUnneedGlobalIP/`) | Content |
| --- | --- |
| `ecdsa`, `ed25519` or `rsa`, depending on `GENERATE_KEY_TYPE` | Private key. Do not give it to anyone |
| The name above + `.pub` | Public key |
| `known_hosts` | Host key of srv.us |

- Backup: copy the private key to a place that others cannot see. If you lose it, you cannot get the same address back
- Moving to another machine: stop the old server first. Then put the private key in `config/ServerUnneedGlobalIP/` of the new server and write its path to `KEY`. With the same key, the address stays the same
- Changing the address: stop the server, delete the private key and the `.pub` file, set `KEY` to `""`, and start the server
- Use one key for only one server. If two servers run with the same key, join requests go to one of them at random. If you copy `config` to set up a second server, delete the key in the copy and set `KEY` to `""`

### Use your own key

Write the path of the private key file to `KEY`.

```
KEY = "C:/Users/<name>/minecraft_key"
```

- Do not add `.pub`. Do not paste the contents of the key either
- Write `/` as the separator, on Windows too
- Keys with a passphrase cannot be used
- On Minecraft before 1.17, use an ECDSA or RSA key. ED25519 keys do not work there
- A relative path starts from the server directory

### Use a readable address

If you have a GitHub or GitLab account, players can also join with `<user name>.gh.srv.us` or `<user name>-1.gl.srv.us`.

1. Add the contents of the `.pub` file of the key in `KEY` to the SSH keys of your own GitHub or GitLab account. On GitHub, choose "Authentication Key" as the type
2. Write the user name to `GITHUBLAB_USER`
3. Restart the server

```
[ServerUnneedGlobalIP] Server address: <user name>.gh.srv.us (players can also join with <random characters>.srv.us)
```

The part in parentheses means that players can also join with other addresses.

Check the following before you register the key.

- The registered key can also be used for git operations (read and write) of that account. It cannot be made read-only. The key has no passphrase, so anyone who can see the files of the server can rewrite your repositories
  - Do not put it on a server that you share with others. When you no longer use it, remove the registration
  - Registering it as a deploy key of a repository does not give you an address with your name
  - If you are worried, do not register it, and use the address with random characters. You can also register it to an account used only for the server, but follow the terms of each service, such as the number of accounts you may create
- The address with your name can be guessed from the user name
- Anyone can read registered public keys at places such as `https://github.com/<user name>.keys`. The address with random characters can be calculated from the public key, so it becomes known too
- If your GitLab user name contains `.` or `_`, the address with your name cannot be used

If only the people you gave the address to should know it, use the automatically created key without registering it, and do not give the `.pub` file to anyone.

## Getting started with HTTP mode

This mode does not use srv.us. You expose HTTP with a tunnel that you set up yourself (such as Cloudflare Tunnel or ngrok).

1. Set `MODE` in `config/serverunneedglobalip-server.toml` of the server to `"HTTP"`. If the file does not exist yet, create it with only the following line. The other config items are added at startup

```
MODE = "HTTP"
```

2. Start the server. It listens only on `HTTP_PORT` (default `8080`) of `127.0.0.1`. The console shows lines like these

```
[ServerUnneedGlobalIP] Listening on http://127.0.0.1:8080 in HTTP mode. Publish this address as https with a tunnel such as Cloudflare Tunnel or ngrok, and tell players the tunnel host name without a port
[ServerUnneedGlobalIP] Ready. Players can join with the tunnel host name
```

Line 1 shows the address the server listens on and explains the next step. Line 2 means that the server is ready and players can join with the host name of the tunnel.

3. Expose `http://127.0.0.1:<HTTP_PORT>` over https with the tunnel (see the examples below)
4. Give the host name of the tunnel (example: `example.trycloudflare.com`) only to the players who join. Do not add `https://` or a port

- The global IP of the server is visible to anyone who knows the host name and to the operator of the tunnel. The global IP of each player is visible to the server and to the operator of the tunnel
- Use a tunnel only after you accept the terms of its service
- Players join in the same way as in SRV_US mode

### Tunnel examples

For both, follow the official documentation of the service to install the tool, then run the command. `8080` is the value of `HTTP_PORT`.

- Cloudflare Tunnel (Quick Tunnel, which you can try without an account)

```
cloudflared tunnel --url http://127.0.0.1:8080
```

  - Give players the host name in the `https://<random name>.trycloudflare.com` that is shown
  - The host name of a Quick Tunnel changes every time you start it. If you want a fixed one, create a named tunnel by following the Cloudflare documentation

- ngrok

```
ngrok http http://127.0.0.1:8080
```

  - Give players the host name in the `https://` address shown at `Forwarding`

## Config

The config files are toml files in the `config` folder of the server and the client. Changes take effect at the next start.

| File | Used by |
| --- | --- |
| `serverunneedglobalip-common.toml` | Server and client |
| `serverunneedglobalip-server.toml` | Server |

Examples with the default values are in [`serverunneedglobalip-common.toml`](config/serverunneedglobalip-common.toml) and [`serverunneedglobalip-server.toml`](config/serverunneedglobalip-server.toml). They are the same as the files that the jars for Minecraft 1.20.5 and later generate. In the jars for 1.20.4 and earlier, the default of `GENERATE_KEY_TYPE` is `ECDSA`.

These are the config items that are changed most often. See the table in [howtowork.md](howtowork.md#config) for all of them.

| Name | File | Default | Description |
| --- | --- | --- | --- |
| `MODE` | server | `SRV_US` | `SRV_US` or `HTTP` (case-sensitive) |
| `KEY` | server | `""` | SSH private key file used in SRV_US mode. If empty, the key in `config/ServerUnneedGlobalIP/` is used (created if there is none), and its path is written here |
| `GITHUBLAB_USER` | server | `""` | GitHub or GitLab user name where the public key of `KEY` is registered. May be empty |
| `GENERATE_KEY_TYPE` | server | `ED25519` (`ECDSA` for 1.20.4 and earlier) | Type of the key to use when `KEY` is empty (created if there is none). `ED25519` (1.17 and later), `ECDSA` or `RSA` |
| `HTTP_PORT` | server | `8080` | TCP port of `127.0.0.1` to listen on in both modes |
| `SUG_PORT` | server | `8080` | UDP port used for UDP hole punching. It does not have to be opened on the router |
| `SERVER_IP` | server | `""` | LAN IPv4 address of the server. If empty, it is detected automatically |
| `STUN1`, `STUN2` | common | `stun.l.google.com:19302`, `stun.cloudflare.com:3478` | STUN servers used for the NAT check (`host:port`) |

- `\` has a special meaning in strings. Write `/` as the path separator
- Write time values as an integer of 1 or more with a unit (`ms`, `s`, `m`, `h`). Example: `5s`
- A file that cannot be read as toml is not rewritten
  - The server prints the reason and the action to take to the console and does not start this mod. The Minecraft server keeps running
  - The client logs the error and uses the default values
- When missing config items are added, the permissions of the file stay the same, and the original file is kept as `.bak` with the same permissions. Fabric for 1.20.5 and later does not create a `.bak` file
- On Forge and NeoForge for 1.20.5 and later, adding missing items also removes the comments you wrote yourself. A file with Japanese comments (generated by an earlier version, or copied from the [Japanese examples](../ja/usage.md#設定)) is rewritten once with English comments at the next start. The values stay the same

## Common errors

### On the player's screen

| Message | What to do |
| --- | --- |
| "NAT check failed" at the player count | Your network does not use a cone NAT, or STUN could not be reached. See the message shown when you join |
| Can't connect because your network doesn't use a cone NAT. | Your network uses a symmetric NAT. Try a different network (such as tethering) |
| Couldn't check your network: no response from STUN. | Check your internet connection and that UDP can be used |
| Couldn't find the server's information. | Check the spelling of the address (and of the ID, if there is one) and that the server is running |
| The server didn't respond. | Check that the server is running, then try again |
| Couldn't reach the server directly. | The network or a firewall on one of the sides is blocking UDP. Also check "NATs that do not drop packets from the WAN" below |
| The server is receiving too many join requests. | Many requests are reaching the server at once. Wait a while and try again |
| Couldn't get valid information from the server over HTTPS. | Ask the server owner to check that the server is running and connected to srv.us or the tunnel |
| The config file has an invalid value. | Fix the config item named in the text that follows, in `config/serverunneedglobalip-common.toml` of the client |
| "Can't resolve hostname" in the server list | Check the spelling of the address. If it is correct, ask the server owner to check that the server is running and connected to srv.us or the tunnel |
| An unexpected error occurred. | Report it to the developer with the log |

- The client log shows the reason, with IP addresses replaced by `<IP>`

### In the server console

Everything this mod prints to the console and the log is in English. The comments in the config files are in English too.

If the mod could not start, `Reason:` and `Action:` (what to do) appear after `[ServerUnneedGlobalIP] This mod could not start, ...`. The Minecraft server keeps running. After you do what `Action:` says, restart the server.

| Cause | Action shown (`Action:`) |
| --- | --- |
| Symmetric NAT | `Change SUG_PORT in the config to another UDP port. If that does not help, change the NAT type of your router to cone NAT, or use a different network` |
| No response from STUN | `Check your internet connection and that a firewall is not blocking UDP. If that does not help, change STUN1 and STUN2 in the config to other STUN servers` |
| `HTTP_PORT` cannot be used | `Change HTTP_PORT in the config to a TCP port that no other program is using` |
| `SUG_PORT` cannot be used | `Change SUG_PORT in the config to a UDP port that no other program is using` |
| The SSH key cannot be used | `Follow the instructions in the reason above` |
| Wrong value in the config | `Fix the config file (serverunneedglobalip-common.toml or serverunneedglobalip-server.toml)` |
| `server-ip` is set | `Set server-ip in server.properties to empty` |
| Other communication failures | `Check your internet connection. If that does not help, set SERVER_IP in the config to the LAN IP address of this machine` |
| Bug in the mod | `This may be a bug in the mod. Report it to the developer with this log` |

- Depending on the port number, a network with a cone NAT may be judged as a symmetric NAT. Changing `SUG_PORT` to another number may fix it (the cause has not been confirmed)

Examples of reasons about keys and config files:

| Reason | What to do |
| --- | --- |
| The SSH private key ... does not exist | Fix the path in `KEY`. If you leave it empty, the key in the default location is used, or created if there is none |
| A key protected by a passphrase cannot be used | Use a key without a passphrase. Automatically created keys have no passphrase |
| ... is not a private key | Remove `.pub` from `KEY` |
| ... cannot be read as an SSH private key | Use an ED25519, ECDSA or RSA key made with `ssh-keygen`. Convert a key of another tool, such as PuTTY, to the OpenSSH format |
| Set KEY to the path of the private key file, not the contents of the key | Delete the contents of the key and write the path of the file |
| The public key file ... does not match the private key ... | Replace the `.pub` file with the correct one, or delete it |
| ... could not be read: ...<br>... could not be read as TOML (UTF-8 without BOM): ... | The toml syntax is wrong. `Invalid integer` or `Invalid escapement` often means that a Windows path is written with `\`. Change it to `/`. If it says `the file is not UTF-8`, save the file as UTF-8 without BOM |
| Could not create the SSH key at ... | Check the permissions and the free space of the directory. If `NoClassDefFoundError` and `Ed25519` follow, set `GENERATE_KEY_TYPE` to `ECDSA` |
| Could not use the srv.us host key file ... | Check the permissions of the file and the directory |

Messages that appear while SRV_US mode is running:

| Message | What to do |
| --- | --- |
| Cannot connect to srv.us. Reconnecting automatically. ... | If `Reconnected to srv.us` or `Server address` appears, you do not have to do anything. If it continues, check that outgoing traffic to TCP port 22 is not blocked. On Minecraft before 1.17, also check that `KEY` is not an ED25519 key. Players in the game are not disconnected, but no one can newly join until it recovers |
| The srv.us host key differs from the saved one, so the connection was stopped. ... | Do not delete `known_hosts` right away. Check with official information from srv.us or from another network that the key has really changed. Only when you have confirmed it, delete the file shown and restart |
| The address named after GITHUBLAB_USER was not assigned. ... | Players can join with the address shown at `Server address`. Check the user name and the registration of the key, then restart |
| Could not write ... to KEY in the config file. ... | You can keep using it. Check the permissions of the config file |

- If `Could not update the server's information. Retrying automatically.` appears while running and continues, check your internet connection
- `The server list information exceeds 32767 characters` means that the info for the server list is too large. It does not affect joining
  - If `so the server icon is not shown` follows, only the icon is missing. Make `server-icon.png` smaller and restart
  - If `even without the server icon` follows, the MOTD, version and player count are missing too. The cause is the number of mods or the length of the MOTD
- If `No HELLO arrived from the peer` keeps appearing in the `Reason:` of `A player could not connect`, check "NATs that do not drop packets from the WAN" below

### Problems of Minecraft and the loaders

These also happen without this mod.

| Version | Problem | What to do |
| --- | --- | --- |
| Minecraft 1.7.10, 1.8 | In rare cases, the game crashes while connecting | Start it again |
| Minecraft before 1.20 | In rare cases, you still join the server after you press "Cancel" while connecting. On Forge for 1.16.1 and earlier, this happens only with normal servers | Disconnect from the server |
| Forge before 12.16.0.1803 (1.9) | The server crashes when a villager harvests beetroots | Use 12.16.0.1803 or later |
| Forge for 1.13.2 and 1.14.2 | A normal server stays at "Pinging...", then "Can't connect to server" appears | Press "Refresh" |
| Forge 26.0.52 to 27.0.47 (1.14.2, 1.14.3) | The game crashes if you click in its window while it is loading | Do not click until the title screen appears. On 1.14.3, use Forge 27.0.49 or later |
| Forge for 1.17.1 | The game may not start on a current Java 17 | Use Java 16 |
| Forge 49.0.1 to 49.0.3 (1.20.3, 1.20.4) | The client stops with "Library directory: `libraries` does not exist" if the launcher uses a separate game folder | On 1.20.4, use Forge 49.0.4 or later. On 1.20.3, use the default game folder of the launcher |

## Supported NATs and limitations

- Only IPv4 is supported
- Both the server and the players need a network with a cone NAT. Players cannot join with a symmetric NAT or on a network that does not pass UDP
- Port forwarding on the router is not needed
- If CGNAT or similar gives you the same global IP as another household, the mod wrongly judges that both are on the same LAN and you cannot join
- On a low-bandwidth network, packet loss may increase, for example right after joining
- See [howtowork.md](howtowork.md#limitations-and-future-features) for the other limitations

### NATs that do not drop packets from the WAN

You may not be able to join from behind a NAT that does not drop new packets arriving on the WAN side (such as a Linux router without a firewall).
This happens on the player's side, because packets from the server arrive before the response that goes through srv.us or the tunnel.

- When it happens, joining fails after about 5 seconds with "Couldn't reach the server directly." Trying again fails almost every time
- What to do: set the router on the player's side to drop or reject new packets arriving on the WAN side
  - If you connect to the router from outside with SSH or VPN, keep those ports allowed
  - If you forward ports for other services, keep those ports allowed too
- Common home routers are expected to have this setting by default (not confirmed)

### Limits of the server list and joining

These are the same in both modes.

- Join the server from the server list. "Direct Connection", `--quickPlayMultiplayer` (`--server` before 1.20) and transfers (1.20.5 and later) use a normal connection until the list shows that it is a server with this mod
- The list tries a normal connection first. It queries `https://<host name>/` only if it could not connect within 5 seconds. Neither srv.us nor tunnels answer on port 25565, so it takes 5 seconds or more until the server appears in the list
- A stopped normal server (with a host name without a port) also gets one query to `https://<host name>/`. Its result may appear up to 10 seconds later
- The server cannot tell who sent a join request. If a third party who knows the address keeps sending requests, other players may become unable to join

## Setting for Linux servers

This mod requests a UDP receive buffer of 4MiB. The default limit on Linux (`net.core.rmem_max`) is too small for this, and communication may become slow for a while.
If the following line appears in the log, set the limit to 4MiB (4194304) or more. The line shows the number of bytes requested and the number of bytes it was limited to.

```
Requested a UDP receive buffer of 4194304 bytes, but it was limited to <number> bytes. On Linux, increase net.core.rmem_max
```

```
sudo sysctl -w net.core.rmem_max=4194304
```

To keep the setting after a reboot, put a file with the following content in `/etc/sysctl.d/` (example: `90-serverunneedglobalip.conf`).

```
net.core.rmem_max = 4194304
```

- After you change it, restart the Minecraft server
- The same applies when the client runs on Linux

## Privacy

- The server exposes the following over https. It is visible to anyone who knows the server address and to the operator of srv.us or the tunnel
  - The global IP and port, and the LAN IP and Minecraft port
  - The same info that a normal server gives for the server list: MOTD, version, icon, player count, names and UUIDs of the players on the server (up to 12) and, on newer versions, whether signed chat is required
  - Mod info, depending on the loader
    - Forge, and NeoForge before 20.4.70-beta (1.20.4): the list of mods and their versions
    - NeoForge from 20.4.70-beta: only the fact that mods are installed
    - Fabric: from 26.3, only the mods that declare a compatibility check. Before that, nothing
- In `server.properties`, you can reduce what is exposed and to whom
  - `hide-online-players=true` (Minecraft 1.18 and later): does not give out the names and UUIDs of the players on the server. The player count is still shown
  - `enable-status=false` (Minecraft 1.16 and later): gives out only the addresses. The MOTD in the list is empty and the player count is `???`
  - `allowed-connection-ids=<ID>` (Minecraft 26.4 and later): gives out the info only to people who know the ID
    - The ID is visible to the operator of srv.us or the tunnel. It is not encrypted in the direct communication when joining either, so it may be visible along the route. Do not use a password that you use elsewhere
- The global IP and port of each player are visible to the server and to the operator of srv.us or the tunnel (because they decrypt https to relay it)
- The global IPs of the server and the players are also visible to the STUN servers used for the NAT check (Google and Cloudflare by default)
- On the first connection to srv.us, the mod cannot verify that the other side is the real srv.us, because srv.us does not publish a host key fingerprint to compare with. From the second connection, it checks that the key is the same as the saved one
- Automatically created keys do not contain a user name or host name. If `GITHUBLAB_USER` is empty, `nomatch` is sent to srv.us as the user name
- If you write a name to `GITHUBLAB_USER`, srv.us asks both GitHub and GitLab about that name to check whether the public key of `KEY` is registered
- `A player could not connect` in the server console includes the address of the player. On Minecraft 1.20.2 and later, set `log-ips` in `server.properties` to `false` to leave it out
- `/ban-ip` works on the real IP address of the player

## Not tested

The mod has not been tested in the following environments.

- Joining between separate real networks
- Behavior of "NATs that do not drop packets from the WAN" on real routers, and the initial settings of home routers
- Windows and macOS
- Servers with `online-mode=true`
- Addresses with your name, using `GITHUBLAB_USER`
- Long connections to srv.us
- HTTP mode with the real Cloudflare Tunnel and ngrok
- SRV_US mode with the real srv.us, with the jars in the tables above
- Minecraft versions in the middle of a row in the tables above that have no Forge or NeoForge build of their own, or on Fabric no Fabric API build with exactly that version in its name. The first and the last version of each row are tested, and so are the other versions in the middle, but those only with their newest loader
- Minecraft versions that just came out, in the last row of each table. They are tested once the loader supports them
- Use together with other mods
