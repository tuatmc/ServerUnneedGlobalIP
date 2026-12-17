#!/usr/bin/env python3
"""ローダーを1つ, 新しいMinecraftに対応させる. モジュールが無い系列なら足し, あればビルドに使うバージョンを上げる.

使い方: ./scripts/minecraft/update.py Fabric 26.5
1行目に変えたモジュールのディレクトリを, 2行目に説明を出す.
"""

import sys

from loaders import find_loader
from mojang import pack_formats, releases
from repository import (
    CATALOG,
    RUNTIMES,
    build_minecraft,
    catalog_key,
    is_patchable,
    module_name,
    newest_module,
    parse,
    series_module,
    series_of,
    substitute,
)
from scaffold import add_module


def main():
    if len(sys.argv) != 3 or sys.argv[1] not in RUNTIMES:
        sys.exit(f"使い方: update.py <{'|'.join(RUNTIMES)}> <Minecraftのバージョン>")
    runtime, minecraft = sys.argv[1:]
    loader = find_loader(runtime, minecraft)
    if minecraft not in releases() or loader is None:
        sys.exit(f"{runtime}は, Minecraftの正式リリースの{minecraft}に対応していない")

    module = module_name(runtime, minecraft)
    if series_module(minecraft, runtime):
        upgrade_module(runtime, module, minecraft, loader)
        summary = f"{runtime}の{module}のモジュールを, Minecraft {minecraft}でビルドする."
    else:
        check_addable(runtime, module, minecraft)
        summary = f"{runtime}の{newest_module(runtime)}のモジュールをコピーして, {module}のモジュールを足す."
        add_module(runtime, module, minecraft, loader)
    print(f"{runtime}/{module}\n{summary} {loader.description}")


def check_addable(runtime, module, minecraft):
    if parse(series_of(minecraft)) < parse(series_of(newest_module(runtime))):
        sys.exit(f"{runtime}の{newest_module(runtime)}より古い系列は足せない: {minecraft}")
    if parse(minecraft) < parse(module):
        sys.exit(f"他のローダーのモジュールが{module}以上だけに対応している: {minecraft}")


def upgrade_module(runtime, module, minecraft, loader):
    """モジュールの名前と最低のバージョンは変えない."""
    if not is_patchable(module):
        sys.exit(f"{module}のモジュールは, 修正リリースに対応しない")
    current = build_minecraft(runtime, module)
    if parse(minecraft) <= parse(current):
        sys.exit(f"{runtime}の{module}のモジュールは, 既に{current}でビルドしている")
    for name, version in loader.catalog.items():
        key = f"{name}-{catalog_key(module)}"
        substitute(CATALOG, rf'^{key} = ".+"$', f'{key} = "{version}"')
    if runtime == "Forge":
        raise_pack_format(module, minecraft)


def raise_pack_format(module, minecraft):
    """前の修正リリースでも読めるように, 最大の番号だけを変える."""
    _, data = pack_formats(minecraft)
    substitute(f"Forge/{module}/src/main/resources/pack.mcmeta", r'"max_format": \d+', f'"max_format": {data}')


if __name__ == "__main__":
    main()
