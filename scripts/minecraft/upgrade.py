#!/usr/bin/env python3
"""モジュールのビルドに使うMinecraftとローダーを, 修正リリースのものに上げる. モジュールの名前と最低のバージョンは変えない.

使い方: ./scripts/minecraft/upgrade.py 26.4.1
使ったローダーのバージョンを, Markdownの表で出す.
"""

import sys

from loaders import build_versions, check_supported, loader_table
from mojang import pack_formats
from repository import CATALOG, build_minecraft, catalog_key, parse, series_of, substitute, upgradable_modules


def main():
    if len(sys.argv) != 2:
        sys.exit("使い方: upgrade.py <Minecraftのバージョン>")
    new = sys.argv[1]
    check_supported(new)
    module = upgradable_modules().get(series_of(new))
    if module is None:
        sys.exit(f"{new}に上げられるモジュールが無い")
    if parse(new) <= parse(build_minecraft(module)):
        sys.exit(f"{module}のモジュールは, 既に{build_minecraft(module)}でビルドしている")

    upgrade_catalog(module, build_versions(new))
    raise_pack_format(module, new)
    print(loader_table(new))


def upgrade_catalog(module, versions):
    for name, version in versions.items():
        key = f"{name}-{catalog_key(module)}"
        substitute(CATALOG, rf'^{key} = ".+"$', f'{key} = "{version}"', 1)


def raise_pack_format(module, new):
    """前の修正リリースでも読めるように, 最大の番号だけを変える."""
    _, data = pack_formats(new)
    path = f"Forge/{module}/src/main/resources/pack.mcmeta"
    substitute(path, r'"max_format": \d+', f'"max_format": {data}', 1)


if __name__ == "__main__":
    main()
