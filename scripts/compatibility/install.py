"""Installs real servers and clients. This is the only part that uses the network, and it never has the mod."""

import hashlib
import json
import os
import shutil
import subprocess
import tarfile
import tempfile
import urllib.error
import urllib.parse
from dataclasses import dataclass
from pathlib import Path

import network
from targets import Target

from download import download, download_json, maven_versions

FORGE = "https://maven.minecraftforge.net/net/minecraftforge/forge"
NEOFORGE = "https://maven.neoforged.net/releases/net/neoforged"
FABRIC_API = "https://api.modrinth.com/v2/project/fabric-api/version"
PORTABLEMC = "portablemc-5.0.6-linux-x86_64-gnu"
PORTABLEMC_URL = f"https://github.com/theorzr/portablemc/releases/download/v5.0.6/{PORTABLEMC}.tar.gz"
PORTABLEMC_SHA256 = "9b55d0d75b4e5a30d697109869a301009c5927883d34746ce212605e8a61ecad"
FABRIC_INSTALLER_URL = "https://maven.fabricmc.net/net/fabricmc/fabric-installer/1.1.1/fabric-installer-1.1.1.jar"
FABRIC_INSTALLER_SHA256 = "2487a69dd6f9d9c2605265a7142d77c26ab62edc620e6bcf810d581d2ee31b79"


@dataclass(frozen=True)
class Game:
    """An installed server and client."""

    server: Path
    client: Path
    network: Path
    libraries: Path
    server_command: list[str]
    client_command: list[str]


class Installer:
    """Installs into a directory, which can be used again."""

    def __init__(self, home: Path):
        self.home = home
        self.minecraft = home / "minecraft"
        self.portablemc = home / "tools" / PORTABLEMC / "portablemc"

    def install(self, target: Target):
        """Install what is still missing, without any mod but Fabric API."""
        server, client, fake = (self.home / "games" / str(target) / name for name in ("server", "client", "network"))
        self._install_portablemc()
        self._install_client(target)
        self._install_server(target, server)
        for game in (server, client):
            _clear(game)
            if target.fabric_api:
                _install_fabric_api(target.fabric_api, game / "mods")
        java = self._java(target)
        network.prepare(fake, java)
        commands = _server_command(java, server), self._client_command(target, client)
        return Game(server, client, fake, self.minecraft / "libraries", *commands)

    def _install_portablemc(self):
        if not self.portablemc.exists():
            archive = _fetch(PORTABLEMC_URL, self.home / "tools/portablemc.tar.gz", "sha256", PORTABLEMC_SHA256)
            with tarfile.open(archive) as content:
                content.extractall(self.home / "tools", filter="data")

    def _install_client(self, target):
        """Also installs the Java that Mojang provides for this Minecraft."""
        _run([*self._portablemc(), "--jvm-policy", "mojang", "--dry", _portablemc_version(target)], self.home)

    def _portablemc(self):
        return [str(self.portablemc), "--output", "machine", "--main-dir", str(self.minecraft), "start"]

    def _client_command(self, target, client):
        options = ["--mc-dir", str(client), "--jvm", self._java(target), "--resolution", "854x480"]
        return [*self._portablemc(), "--fetch-exclude-all", *options, _version_id(target)]

    def _install_server(self, target, server):
        if (server / "installed").exists():
            return
        shutil.rmtree(server, ignore_errors=True)
        server.mkdir(parents=True)
        if target.runtime == "Fabric":
            installer = _fetch(FABRIC_INSTALLER_URL, server / "installer.jar", "sha256", FABRIC_INSTALLER_SHA256)
            options = ["server", "-mcversion", target.minecraft, "-loader", target.loader, "-downloadMinecraft"]
        else:
            url = _installer_url(target)
            installer = _fetch(url, server / "installer.jar", *_published_checksum(url))
            options = ["--installServer"]
        _run([self._java(target), "-jar", str(installer), *options], server)
        installer.unlink()
        (server / "installed").touch()

    def _java(self, target):
        versions = self.minecraft / "versions"
        description = json.loads((versions / target.minecraft / f"{target.minecraft}.json").read_text())
        return str(self.minecraft / "jvm" / description["javaVersion"]["component"] / "bin/java")


def _clear(game):
    """Remove what an earlier check left, so that the mod is not there while the network is."""
    for name in ("mods", "config", "world", "logs", "crash-reports"):
        shutil.rmtree(game / name, ignore_errors=True)
    (game / "mods").mkdir(parents=True)


def _server_command(java, server):
    if (server / "fabric-server-launch.jar").exists():
        logging = Path(__file__).with_name("log4j2.xml")
        return [java, "-Xmx2g", f"-Dlog4j.configurationFile={logging}", "-jar", "fabric-server-launch.jar", "nogui"]
    arguments = next(server.glob("libraries/net/*/*forge/*/unix_args.txt"), None)
    start = [f"@{arguments}"] if arguments else ["-jar", next(server.glob("*forge*.jar")).name]
    return [java, "-Xmx2g", *start, "nogui"]


def _portablemc_version(target):
    if target.runtime == "Fabric":
        return f"fabric:{target.minecraft}:{target.loader}"
    return f"{target.runtime.lower()}::{_full_version(target)}"


def _version_id(target):
    if target.runtime == "Fabric":
        return f"fabric-{target.minecraft}-{target.loader}"
    return f"{target.runtime.lower()}-{_full_version(target)}"


def _installer_url(target):
    version = _full_version(target)
    if target.runtime == "Forge":
        return f"{FORGE}/{version}/forge-{version}-installer.jar"
    artifact = "forge" if version.startswith("1.20.1-") else "neoforge"
    return f"{NEOFORGE}/{artifact}/{version}/{artifact}-{version}-installer.jar"


def _full_version(target):
    """Return the version in the Maven repository. Some old builds of Forge repeat the Minecraft version at the end."""
    if target.runtime == "NeoForge":
        return f"1.20.1-{target.loader}" if target.minecraft == "1.20.1" else target.loader
    version = f"{target.minecraft}-{target.loader}"
    published = maven_versions(f"{FORGE}/maven-metadata.xml")
    full = next((v for v in published if v == version or v.startswith(f"{version}-")), None)
    if full is None:
        raise OSError(f"Forge {version} is not in the Maven repository yet")
    return full


def _install_fabric_api(version, mods):
    """Use Modrinth, because the old jars in the Maven repository of Fabric do not contain the API."""
    files = download_json(f"{FABRIC_API}/{urllib.parse.quote(version, safe='')}")["files"]
    file = next((file for file in files if file["primary"]), files[0])
    _fetch(file["url"], mods / "fabric-api.jar", "sha512", file["hashes"]["sha512"])


def _published_checksum(url):
    """Return the algorithm and the checksum. Some old builds of Forge have no SHA-256."""
    try:
        return "sha256", download(f"{url}.sha256").decode().strip()
    except urllib.error.HTTPError as error:
        if error.code != 404:
            raise
        return "sha1", download(f"{url}.sha1").decode().strip()


def _fetch(url, target, algorithm, checksum):
    content = download(url)
    if hashlib.new(algorithm, content).hexdigest() != checksum:
        raise OSError(f"Wrong checksum: {url}")
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(content)
    return target


def _run(command, directory):
    """Run an installer. Show its output only if it fails. portablemc leaves its files in the temporary directory."""
    with tempfile.TemporaryDirectory() as temporary:
        result = subprocess.run(command, cwd=directory, env={**os.environ, "TMPDIR": temporary}, timeout=900,
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    if result.returncode:
        print(result.stdout.decode(errors="replace")[-3000:])
        result.check_returncode()
