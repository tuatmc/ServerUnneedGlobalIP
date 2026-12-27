# ServerUnneedGlobalIP

Host a Minecraft server without a global IP or port forwarding.

For Forge (Minecraft 1.7.10 and later), Fabric (1.14 and later) and NeoForge (1.20.1 and later).

## How to use

1. [Choose the jar](docs/en/usage.md#choose-the-jar) for your loader and Minecraft version, and install it on server and client.
2. Start server.
3. Share the address printed in server console. (`<randnum>.srv.us`)
4. Add it to the server list and join.

## IMPORTANT

- Hosting is not guaranteed. It will not work in an unfavorable network.
- Your global IP is visible to [srv.us](https://srv.us) and anyone who knows the address.

## Custom Domain

### Use GitHub or GitLab username

- Set `GITHUBLAB_USER` and `KEY` (private key registered there) in server config.
- Address: `<username>.gh.srv.us` or `<username>-1.gl.srv.us`

### Use HTTP Mode

- Set `MODE` to `HTTP` in server config.
- Relay `HTTP_PORT` with ngrok or Cloudflare Tunnel, and share its host name.

- This mod is still under development. It may contain bugs or security risks.
- Your feedback is welcome!

Details: [English](docs/en/usage.md), [日本語](docs/ja/usage.md) 
