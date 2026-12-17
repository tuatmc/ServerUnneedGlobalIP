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


def modules(runtime=r"\w+"):
    """ランタイムにモジュールがあるバージョンを返す. ランタイムを省くと全て."""
    settings = (ROOT / "settings.gradle.kts").read_text()
    return set(re.findall(rf'^include\(":{runtime}:(.+)"\)$', settings, re.MULTILINE))


def newest_module(runtime):
    """モジュールがある最新のバージョンを返す."""
    return max(modules(runtime), key=parse)


def series_module(minecraft, runtime=r"\w+"):
    """Minecraftと同じ系列の, 最新のモジュールを返す. 無ければNone."""
    same_series = [module for module in modules(runtime) if series_of(module) == series_of(minecraft)]
    return max(same_series, key=parse, default=None)


def is_patchable(module):
    """修正リリースにも対応するモジュールか. 1.21.xは最後の数字が違うだけでも互換性がない."""
    return not module.startswith("1.")


def module_name(runtime, minecraft):
    """Minecraftに使うモジュールの名前を返す. ランタイムに同じ系列のモジュールが無ければ, 他のランタイムに合わせる."""
    return series_module(minecraft, runtime) or series_module(minecraft) or minecraft


def build_minecraft(runtime, module):
    """モジュールのビルドに使うMinecraftのバージョンを返す. NeoForgeのバージョンはMinecraftの3つの数字で始まる."""
    versions = tomllib.loads((ROOT / CATALOG).read_text())["versions"]
    if runtime == "NeoForge":
        return ".".join(versions[f"neoforge-{catalog_key(module)}"].split(".")[:3]).removesuffix(".0")
    return versions[f"{runtime.lower()}-minecraft-{catalog_key(module)}"]


def catalog_key(module):
    """libs.versions.tomlで使う名前を返す. 26.4ならmc264."""
    return f"mc{module.replace('.', '')}"


def substitute(path, pattern, replacement):
    """ちょうど1個を置き換える. 数が違えば, ファイルの形が変わっているので止める."""
    file = ROOT / path
    text, replaced = re.subn(pattern, replacement, file.read_text(), flags=re.MULTILINE)
    if replaced != 1:
        sys.exit(f"{path}の形が想定と違う. {pattern} が1個ではなく{replaced}個ある")
    file.write_text(text)
