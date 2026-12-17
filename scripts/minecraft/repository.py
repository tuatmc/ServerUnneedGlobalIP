"""このリポジトリが対応しているMinecraftのバージョン."""

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RUNTIMES = ("Fabric", "Forge", "NeoForge")


def parse(version):
    """バージョンを, 大小を比べられる形にする. 正式リリースの形でなければ失敗する."""
    return tuple(int(number) for number in version.split("."))


def series_of(version):
    """バージョンの系列を返す. 26.4.1なら26.4."""
    return ".".join(version.split(".")[:2])


def is_newer_series(version, than):
    """versionの系列が, thanの系列より新しいか."""
    return parse(series_of(version)) > parse(series_of(than))


def newest_module():
    """モジュールがある最新のバージョンを返す."""
    settings = (ROOT / "settings.gradle.kts").read_text()
    versions = re.findall(r'^include\(":\w+:(.+)"\)$', settings, re.MULTILINE)
    return max(versions, key=parse)
