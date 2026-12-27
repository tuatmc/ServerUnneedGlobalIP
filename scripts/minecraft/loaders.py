"""The newest loaders for a Minecraft. Snapshot builds do not count as support."""

import re
import sys
from dataclasses import dataclass

from download import download_json, maven_versions
from modules import parse

FABRIC_META = "https://meta.fabricmc.net/v2/versions"
FABRIC_API = "https://api.modrinth.com/v2/project/fabric-api/version?include_changelog=false&game_versions=%5B%22{}%22%5D"
FORGE = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json"
NEOFORGE = "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"
# 68.0.2, 26.4.1.5-beta and 0.170.1+26.4.1
VERSION = re.compile(r"[0-9]+(\.[0-9]+)+(-beta|\+[0-9]+(\.[0-9]+)+)?")


@dataclass(frozen=True)
class Loader:
    """A loader version. newest holds the properties that a module declares for it."""

    newest: dict[str, str]
    description: str

    def __post_init__(self):
        """Stop at anything but a version, because the values go into the declaration and the PR."""
        for name, version in self.newest.items():
            if not VERSION.fullmatch(version):
                sys.exit(f"Not a version for {name}: {version!r}")


def find_loader(runtime, minecraft):
    """Return the newest loader for a Minecraft release, or None."""
    return {"Fabric": _fabric, "Forge": _forge, "NeoForge": _neoforge}[runtime](minecraft)


def _fabric(minecraft):
    games = download_json(f"{FABRIC_META}/game")
    api = _fabric_api(minecraft)
    if api is None or not any(game["version"] == minecraft and game["stable"] for game in games):
        return None
    loader = next(loader["version"] for loader in download_json(f"{FABRIC_META}/loader") if loader["stable"])
    newest = {"newestMinecraft": minecraft, "newestLoader": loader, "newestFabricApi": api}
    return Loader(newest, f"Fabric Loader {loader}, Fabric API {api}")


def _fabric_api(minecraft):
    """Snapshot builds use the same version form, so pick only those that name the release."""
    suffix = f"+{minecraft}"
    versions = [entry["version_number"] for entry in download_json(FABRIC_API.format(minecraft))]
    supported = [v for v in versions if re.fullmatch(r"[\d.]+" + re.escape(suffix), v)]
    return max(supported, key=lambda v: parse(v.removesuffix(suffix)), default=None)


def _forge(minecraft):
    version = download_json(FORGE)["promos"].get(f"{minecraft}-latest")
    return version and Loader({"newestMinecraft": minecraft, "newestLoader": version}, f"Forge {version}")


def _neoforge(minecraft):
    """Versions are the Minecraft numbers without 1. plus a build number: 26.4.0.1 for 26.4, 21.1.1 for 1.21.1."""
    prefix = (minecraft if minecraft.count(".") == 2 else f"{minecraft}.0").removeprefix("1.")
    versions = [v for v in maven_versions(NEOFORGE) if re.fullmatch(re.escape(prefix) + r"\.\d+(-beta)?", v)]
    releases = [v for v in versions if not v.endswith("-beta")]
    newest = max(releases or versions, key=lambda v: parse(v.removesuffix("-beta")), default=None)
    return newest and Loader({"newestMinecraft": minecraft, "newestLoader": newest}, f"NeoForge {newest}")
