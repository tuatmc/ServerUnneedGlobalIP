"""各ローダーの, Minecraftに対応する最新のバージョン."""

import re
import sys
from dataclasses import dataclass

from download import download_json, maven_versions
from mojang import release_dates
from repository import parse

FABRIC_META = "https://meta.fabricmc.net/v2/versions"
FABRIC_API = "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml"
FORGE = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json"
NEOFORGE = "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"


@dataclass(frozen=True)
class Loader:
    """ローダーのバージョン. 対応するものが無ければversionはNone."""

    name: str
    version: str | None
    status: str = "正式リリース"


def find_loaders(minecraft):
    """全てのローダーのバージョンを返す."""
    return [
        _fabric_loader(minecraft),
        _fabric_api(minecraft),
        _forge(minecraft),
        _neoforge(minecraft),
    ]


def missing_loaders(minecraft):
    """対応するバージョンが無いローダーの名前を返す."""
    return [loader.name for loader in find_loaders(minecraft) if loader.version is None]


def check_supported(minecraft):
    """Minecraftの正式リリースで, 全てのローダーが対応していなければ止める."""
    if minecraft not in release_dates():
        sys.exit(f"{minecraft}はMinecraftの正式リリースではない")
    if missing := missing_loaders(minecraft):
        sys.exit(f"{minecraft}に対応するバージョンが無い: {', '.join(missing)}")


def build_versions(minecraft):
    """ビルドに使うバージョンを, libs.versions.tomlで使う名前と一緒に返す."""
    versions = {loader.name: loader.version for loader in find_loaders(minecraft)}
    return {
        "fabric-api": versions["Fabric API"],
        "fabric-loader": versions["Fabric Loader"],
        "forge": versions["Forge"],
        "minecraft": minecraft,
        "neoforge": versions["NeoForge"],
    }


def loader_table(minecraft):
    """ローダーのバージョンをMarkdownの表にする."""
    rows = [f"| {loader.name} | {loader.version} | {loader.status} |" for loader in find_loaders(minecraft)]
    return "\n".join(["| ローダー | バージョン | 状態 |", "| --- | --- | --- |", *rows])


def _fabric_loader(minecraft):
    games = download_json(f"{FABRIC_META}/game")
    supported = any(game["version"] == minecraft and game["stable"] for game in games)
    loaders = download_json(f"{FABRIC_META}/loader")
    newest = next(loader["version"] for loader in loaders if loader["stable"])
    return Loader("Fabric Loader", newest if supported else None)


def _fabric_api(minecraft):
    """snapshotの段階から正式リリースと同じ名前で出るので, これだけでは対応したと言えない."""
    suffix = f"+{minecraft}"
    versions = [v for v in maven_versions(FABRIC_API) if re.fullmatch(r"[\d.]+" + re.escape(suffix), v)]
    newest = max(versions, key=lambda v: parse(v.removesuffix(suffix)), default=None)
    return Loader("Fabric API", newest)


def _forge(minecraft):
    promotions = download_json(FORGE)["promos"]
    if recommended := promotions.get(f"{minecraft}-recommended"):
        return Loader("Forge", recommended, "推奨バージョン")
    return Loader("Forge", promotions.get(f"{minecraft}-latest"), "推奨バージョンではない")


def _neoforge(minecraft):
    """バージョンはMinecraftの3つの数字の後に番号が付く. 26.4用は26.4.0.1, 26.4.1用は26.4.1.1."""
    prefix = minecraft if minecraft.count(".") == 2 else f"{minecraft}.0"
    versions = [v for v in maven_versions(NEOFORGE) if re.fullmatch(re.escape(prefix) + r"\.\d+(-beta)?", v)]
    releases = [v for v in versions if not v.endswith("-beta")]
    newest = max(releases or versions, key=lambda v: parse(v.removesuffix("-beta")), default=None)
    return Loader("NeoForge", newest, "正式リリース" if releases else "ベータ")
