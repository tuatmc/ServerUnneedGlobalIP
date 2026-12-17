"""最新のモジュールをコピーして, 新しい系列のモジュールの雛形を作る."""

import re
import subprocess
import sys

from mojang import pack_formats
from repository import CATALOG, ROOT, RUNTIMES, catalog_key, modules, newest_module, parse, substitute

USAGE = "docs/ja/usage.md"


def add_module(runtime, module, minecraft, loader):
    previous = newest_module(runtime)
    if module not in modules():
        add_series(module)
    copy_directory(f"{runtime}/{previous}", f"{runtime}/{module}")
    build = ROOT / runtime / module / "build.gradle.kts"
    build.write_text(build.read_text().replace(catalog_key(previous), catalog_key(module)))
    if runtime == "Forge":
        set_pack_formats(module, *pack_formats(minecraft))
    substitute(
        "settings.gradle.kts",
        rf'^include\(":{runtime}:{re.escape(previous)}"\)$',
        rf'include(":{runtime}:{module}")\n\g<0>',
    )
    add_to_catalog(runtime, previous, module, loader)
    add_to_documents(runtime, previous, module, loader)


def add_series(module):
    """全てのランタイムで共有するものを, 一つ前の系列からコピーする."""
    previous = max((other for other in modules() if parse(other) < parse(module)), key=parse)
    for shared in ("minecraft", "minecraftClient"):
        copy_directory(f"core/src/{shared}-{previous}", f"core/src/{shared}-{module}")
    row = rf"| {module} |{' 未対応 |' * len(RUNTIMES)}\1"
    substitute(USAGE, rf"^\| {re.escape(previous)} \| .+ \|( \d+ \|)$", rf"{row}\n\g<0>")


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


def set_pack_formats(module, resource, data):
    path = f"Forge/{module}/src/main/resources/pack.mcmeta"
    substitute(path, r'"min_format": \d+', f'"min_format": {resource}')
    substitute(path, r'"max_format": \d+', f'"max_format": {data}')


def add_to_catalog(runtime, previous, module, loader):
    """最低のバージョンには, 動くと確かめるまでビルドに使うバージョンを入れておく."""
    old_key, new_key = catalog_key(previous), catalog_key(module)
    for name, version in {**loader.catalog, f"{runtime.lower()}-min": loader.version}.items():
        substitute(CATALOG, rf'^{name}-{old_key} = ".+"$', rf'\g<0>\n{name}-{new_key} = "{version}"')
    if runtime == "Fabric":
        for name in loader.catalog:
            substitute(
                CATALOG,
                rf"^{name}-{old_key} = {{.+}}$",
                lambda line: f"{line[0]}\n{line[0].replace(old_key, new_key)}",
            )


def add_to_documents(runtime, previous, module, loader):
    old = re.escape(previous)
    cells_before = rf"^\| {re.escape(module)} (?:\| [^|]+ ){{{RUNTIMES.index(runtime)}}}"
    substitute(USAGE, rf"^(\| {runtime} \| )({old}, )", rf"\g<1>{module}, \2")
    substitute(USAGE, rf"({cells_before}\| )未対応 ", rf"\g<1>{loader.version} ")
    substitute(
        "docs/ja/development.md",
        rf"^\| {runtime} \| {old} (\| .+ \|)$",
        rf"| {runtime} | {module} \1\n| .. | {previous} \1",
    )
