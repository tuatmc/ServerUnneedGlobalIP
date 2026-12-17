"""Minecraftに対応する最新のローダー. スナップショット用のものは, 対応したとみなさない."""

import re
from dataclasses import dataclass

from download import download_json, maven_versions
from repository import parse

FABRIC_META = "https://meta.fabricmc.net/v2/versions"
FABRIC_API = "https://api.modrinth.com/v2/project/fabric-api/version?include_changelog=false&game_versions=%5B%22{}%22%5D"
FORGE = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json"
NEOFORGE = "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"


@dataclass(frozen=True)
class Loader:
    """ローダーのバージョン. catalogは, libs.versions.tomlで使う名前とバージョン."""

    version: str
    catalog: dict[str, str]
    description: str


def find_loader(runtime, minecraft):
    """Minecraftの正式リリースに対応する最新のローダーを返す. 無ければNone."""
    return {"Fabric": _fabric, "Forge": _forge, "NeoForge": _neoforge}[runtime](minecraft)


def _fabric(minecraft):
    games = download_json(f"{FABRIC_META}/game")
    api = _fabric_api(minecraft)
    if api is None or not any(game["version"] == minecraft and game["stable"] for game in games):
        return None
    loader = next(loader["version"] for loader in download_json(f"{FABRIC_META}/loader") if loader["stable"])
    catalog = {"fabric-api": api, "fabric-loader": loader, "fabric-minecraft": minecraft}
    return Loader(loader, catalog, f"Fabric Loader {loader}, Fabric API {api}")


def _fabric_api(minecraft):
    """スナップショット用も同じ形のバージョンで出るので, 正式リリースに対応すると書かれたものだけを選ぶ."""
    suffix = f"+{minecraft}"
    versions = [entry["version_number"] for entry in download_json(FABRIC_API.format(minecraft))]
    supported = [v for v in versions if re.fullmatch(r"[\d.]+" + re.escape(suffix), v)]
    return max(supported, key=lambda v: parse(v.removesuffix(suffix)), default=None)


def _forge(minecraft):
    promotions = download_json(FORGE)["promos"]
    recommended = promotions.get(f"{minecraft}-recommended")
    version = recommended or promotions.get(f"{minecraft}-latest")
    if version is None:
        return None
    status = "推奨バージョン" if recommended else "推奨バージョンではない"
    return Loader(version, {"forge": version, "forge-minecraft": minecraft}, f"Forge {version} ({status})")


def _neoforge(minecraft):
    """バージョンはMinecraftの3つの数字の後に番号が付く. 26.4用は26.4.0.1, 26.4.1用は26.4.1.1."""
    prefix = minecraft if minecraft.count(".") == 2 else f"{minecraft}.0"
    versions = [v for v in maven_versions(NEOFORGE) if re.fullmatch(re.escape(prefix) + r"\.\d+(-beta)?", v)]
    releases = [v for v in versions if not v.endswith("-beta")]
    newest = max(releases or versions, key=lambda v: parse(v.removesuffix("-beta")), default=None)
    return newest and Loader(newest, {"neoforge": newest}, f"NeoForge {newest}")
