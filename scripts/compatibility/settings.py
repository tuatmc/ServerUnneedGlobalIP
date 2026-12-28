"""Puts the mod and the settings of the check into an installed game."""

import shutil
import struct
from pathlib import Path

import network
from screen import png

SERVER_PORT = 25566  # On 25565 the client would join without the mod
PLAYER = "Check"
ICON_COLOR = bytes((18, 200, 77))
MOD_CONFIG = {
    "common": [f'STUN{i} = "127.0.0.1:{port}"' for i, port in enumerate(network.STUN_PORTS, 1)],
    # Nothing is at SERVER_IP, so the client can join only through the global address
    "server": ['MODE = "HTTP"', 'SERVER_IP = "192.168.0.10"', f"SUG_PORT = {network.SUG_PORT}",
               f"HTTP_PORT = {network.HTTP_PORT}"],
}
SERVER_PROPERTIES = [
    "server-ip=127.0.0.1", f"server-port={SERVER_PORT}", "online-mode=false", "white-list=false", "level-type=flat",
    "view-distance=4", "max-tick-time=-1", "sync-chunk-writes=false",
    # The first Forge for 1.9 crashes when a villager harvests beetroots
    "generate-structures=false",
]
OPTIONS = [
    "lang:en_us", "guiScale:2", "renderDistance:4", "pauseOnLostFocus:false", "onboardAccessibility:false",
    "skipMultiplayerWarning:true", "joinedFirstServer:true", "tutorialStep:none", "narrator:0",
    # Minecraft 1.7.10 crashes if it plays a sound without a sound device
    "soundCategory_master:0.0", "soundCategory_music:0.0",
]


def write(game, jar: Path):
    for directory in (game.server, game.client):
        shutil.copy(jar, directory / "mods")
    _write_lines(game.client / "config/serverunneedglobalip-common.toml", MOD_CONFIG["common"])
    for name, lines in MOD_CONFIG.items():
        _write_lines(game.server / f"config/serverunneedglobalip-{name}.toml", lines)
    _write_lines(game.server / "server.properties", SERVER_PROPERTIES)
    _write_lines(game.server / "eula.txt", ["eula=true"])
    (game.server / "server-icon.png").write_bytes(png([ICON_COLOR * 64] * 64))
    _write_lines(game.client / "options.txt", OPTIONS)
    (game.client / "servers.dat").write_bytes(_server_list(network.HOST))


def _write_lines(file, lines):
    file.parent.mkdir(exist_ok=True)
    file.write_text("\n".join(lines) + "\n")


def _server_list(address):
    """Return a server list with one server, in the NBT format."""
    entry = b"".join(b"\x08" + _text(name) + _text(address) for name in ("name", "ip")) + b"\x00"
    return b"\x0a" + _text("") + b"\x09" + _text("servers") + b"\x0a" + struct.pack("!i", 1) + entry + b"\x00"


def _text(value):
    return struct.pack("!H", len(value)) + value.encode()
