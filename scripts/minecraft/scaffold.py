#!/usr/bin/env python3
"""最新のモジュールをコピーして, 新しいMinecraftのバージョンの雛形を作る.

使い方: ./scripts/minecraft/scaffold.py 26.4
使ったローダーのバージョンを, Markdownの表で出す.
"""

import re
import subprocess
import sys

from loaders import build_versions, check_supported, loader_table
from mojang import pack_formats
from repository import CATALOG, ROOT, RUNTIMES, catalog_key, is_newer_series, newest_module, substitute


def main():
    if len(sys.argv) != 2:
        sys.exit("使い方: scaffold.py <Minecraftのバージョン>")
    new, old = sys.argv[1], newest_module()
    check_supported(new)
    if not is_newer_series(new, old):
        sys.exit(f"{old}と同じか古い系列は追加できない: {new}")
    versions = build_versions(new)
    formats = pack_formats(new)

    copy_sources(old, new)
    set_pack_formats(new, *formats)
    include_modules(old, new)
    add_to_catalog(old, new, versions)
    add_to_usage(old, new, versions)
    add_to_development(old, new)
    print(loader_table(new))


def copy_sources(old, new):
    copy_directory(f"core/src/minecraftClient-{old}", f"core/src/minecraftClient-{new}")
    for runtime in RUNTIMES:
        copy_directory(f"{runtime}/{old}", f"{runtime}/{new}")
        build = ROOT / runtime / new / "build.gradle.kts"
        build.write_text(build.read_text().replace(catalog_key(old), catalog_key(new)))


def copy_directory(source, target):
    """ビルドの結果などを含めないように, Gitで管理しているファイルだけをコピーする."""
    listed = subprocess.run(
        ["git", "ls-files", "-z", source], cwd=ROOT, check=True, capture_output=True, text=True
    )
    files = listed.stdout.split("\0")[:-1]
    if not files:
        sys.exit(f"{source}にファイルが無い")
    for file in files:
        copied = ROOT / target / file.removeprefix(f"{source}/")
        copied.parent.mkdir(parents=True, exist_ok=True)
        copied.write_bytes((ROOT / file).read_bytes())


def set_pack_formats(new, resource, data):
    path = f"Forge/{new}/src/main/resources/pack.mcmeta"
    substitute(path, r'"min_format": \d+', f'"min_format": {resource}', 1)
    substitute(path, r'"max_format": \d+', f'"max_format": {data}', 1)


def include_modules(old, new):
    pattern = rf'^include\(":(\w+):{re.escape(old)}"\)$'
    substitute("settings.gradle.kts", pattern, rf'include(":\1:{new}")\n\g<0>', len(RUNTIMES))


def add_to_catalog(old, new, versions):
    """最低のバージョンには, 動くと確かめるまでビルドに使うバージョンを入れておく."""
    values = versions | {
        "fabric-min": versions["fabric-loader"],
        "forge-min": versions["forge"],
        "neoforge-min": versions["neoforge"],
    }
    old_key, new_key = catalog_key(old), catalog_key(new)
    substitute(
        CATALOG,
        rf'^(.+)-{old_key} = ".+"$',
        lambda line: f'{line[0]}\n{line[1]}-{new_key} = "{values[line[1]]}"',
        len(values),
    )
    substitute(
        CATALOG,
        rf"^.+-{old_key} = {{.+}}$",
        lambda line: f"{line[0]}\n{line[0].replace(old_key, new_key)}",
        3,
    )


def add_to_usage(old, new, versions):
    document = "docs/ja/usage.md"
    old_pattern = re.escape(old)
    row = f"| {new} | {versions['fabric-loader']} | {versions['forge']} | {versions['neoforge']} |"
    substitute(document, rf"^(\| \w+ \| )({old_pattern}, )", rf"\g<1>{new}, \2", len(RUNTIMES))
    substitute(document, rf"^\| {old_pattern} \| .+ \|( \d+ \|)$", rf"{row}\1\n\g<0>", 1)


def add_to_development(old, new):
    pattern = rf"^\| (\w+) \| {re.escape(old)} (\| .+ \|)$"
    rows = rf"| \1 | {new} \2\n| .. | {old} \2"
    substitute("docs/ja/development.md", pattern, rows, len(RUNTIMES))


if __name__ == "__main__":
    main()
