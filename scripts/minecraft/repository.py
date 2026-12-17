"""このリポジトリが対応しているMinecraftのバージョン."""

import re
import sys
import tomllib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RUNTIMES = ("Fabric", "Forge", "NeoForge")
CATALOG = "gradle/libs.versions.toml"


def parse(version):
    """バージョンを, 大小を比べられる形にする. 正式リリースの形でなければ失敗する."""
    return tuple(int(number) for number in version.split("."))


def series_of(version):
    """バージョンの系列を返す. 26.4.1なら26.4."""
    return ".".join(version.split(".")[:2])


def is_newer_series(version, than):
    """versionの系列が, thanの系列より新しいか."""
    return parse(series_of(version)) > parse(series_of(than))


def modules():
    """モジュールがあるバージョンを返す."""
    settings = (ROOT / "settings.gradle.kts").read_text()
    return set(re.findall(r'^include\(":\w+:(.+)"\)$', settings, re.MULTILINE))


def newest_module():
    """モジュールがある最新のバージョンを返す."""
    return max(modules(), key=parse)


def upgradable_modules():
    """系列と, その修正リリースにも対応するモジュールを返す. 1.21.xは最後の数字が違うだけでも互換性がない."""
    return {series_of(module): module for module in sorted(modules(), key=parse) if not module.startswith("1.")}


def build_minecraft(module):
    """モジュールのビルドに使うMinecraftのバージョンを返す."""
    catalog = tomllib.loads((ROOT / CATALOG).read_text())
    return catalog["versions"][f"minecraft-{catalog_key(module)}"]


def catalog_key(module):
    """libs.versions.tomlで使う名前を返す. 26.4ならmc264."""
    return f"mc{module.replace('.', '')}"


def substitute(path, pattern, replacement, count):
    """ちょうどcount個を置き換える. 数が違えば, ファイルの形が変わっているので止める."""
    file = ROOT / path
    text, replaced = re.subn(pattern, replacement, file.read_text(), flags=re.MULTILINE)
    if replaced != count:
        sys.exit(f"{path}の形が想定と違う. {pattern} が{count}個ではなく{replaced}個ある")
    file.write_text(text)
