"""Create the scaffold of a module for a new series by copying the newest module."""

import re
import subprocess
import sys

from mojang import pack_formats
from repository import CATALOG, ROOT, RUNTIMES, catalog_key, modules, newest_module, parse, substitute

UNSUPPORTED = {"docs/ja": "未対応", "docs/en": "Not supported"}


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
    for docs, unsupported in UNSUPPORTED.items():
        add_to_usage(f"{docs}/usage.md", unsupported, runtime, previous, module, loader)
        add_to_development(f"{docs}/development.md", runtime, previous, module)


def add_series(module):
    """Copy what all runtimes share from the previous series."""
    previous = max((other for other in modules() if parse(other) < parse(module)), key=parse)
    for shared in ("minecraft", "minecraftClient"):
        copy_directory(f"core/java21/src/{shared}-{previous}", f"core/java21/src/{shared}-{module}")
    for docs, unsupported in UNSUPPORTED.items():
        row = rf"| {module} |{f' {unsupported} |' * len(RUNTIMES)}\1"
        substitute(f"{docs}/usage.md", rf"^\| {re.escape(previous)} \| .+ \|( \d+ \|)$", rf"{row}\n\g<0>")


def copy_directory(source, target):
    """Copy only the files tracked by Git, to leave out build results and the like."""
    listed = subprocess.run(
        ["git", "ls-files", "-z", source], cwd=ROOT, check=True, capture_output=True, text=True
    )
    files = listed.stdout.split("\0")[:-1]
    if not files:
        sys.exit(f"No files in {source}")
    for file in files:
        copied = ROOT / target / file.removeprefix(f"{source}/")
        copied.parent.mkdir(parents=True, exist_ok=True)
        copied.write_bytes((ROOT / file).read_bytes())


def set_pack_formats(module, resource, data):
    path = f"Forge/{module}/src/main/resources/pack.mcmeta"
    substitute(path, r'"min_format": \d+', f'"min_format": {resource}')
    substitute(path, r'"max_format": \d+', f'"max_format": {data}')


def add_to_catalog(runtime, previous, module, loader):
    """Use the build version as the minimum version until an older one is confirmed to work."""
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


def add_to_usage(path, unsupported, runtime, previous, module, loader):
    cells_before = rf"^\| {re.escape(module)} (?:\| [^|]+ ){{{RUNTIMES.index(runtime)}}}"
    substitute(path, rf"^(\| {runtime} \| )({re.escape(previous)}, )", rf"\g<1>{module}, \2")
    substitute(path, rf"({cells_before}\| ){unsupported} ", rf"\g<1>{loader.version} ")


def add_to_development(path, runtime, previous, module):
    substitute(
        path,
        rf"^\| {runtime} \| {re.escape(previous)} (\| .+ \|)$",
        rf"| {runtime} | {module} \1\n| .. | {previous} \1",
    )
