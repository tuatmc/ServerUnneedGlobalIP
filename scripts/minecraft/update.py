#!/usr/bin/env python3
"""Make one loader support a new Minecraft.

Adds a module for a series that has none, otherwise raises the version the module is built with.

Usage: ./scripts/minecraft/update.py Fabric 26.5
Prints the changed module directory on line 1 and a description on line 2.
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
        sys.exit(f"Usage: update.py <{'|'.join(RUNTIMES)}> <Minecraft version>")
    runtime, minecraft = sys.argv[1:]
    loader = find_loader(runtime, minecraft)
    if minecraft not in releases() or loader is None:
        sys.exit(f"{runtime} does not support Minecraft release {minecraft}")

    module = module_name(runtime, minecraft)
    if series_module(minecraft, runtime):
        upgrade_module(runtime, module, minecraft, loader)
        summary = f"Build the {runtime} {module} module with Minecraft {minecraft}."
    else:
        check_addable(runtime, module, minecraft)
        summary = f"Add the {runtime} {module} module, copied from the {newest_module(runtime)} module."
        add_module(runtime, module, minecraft, loader)
    print(f"{runtime}/{module}\n{summary} {loader.description}")


def check_addable(runtime, module, minecraft):
    if parse(series_of(minecraft)) < parse(series_of(newest_module(runtime))):
        sys.exit(f"Cannot add a series older than {runtime} {newest_module(runtime)}: {minecraft}")
    if parse(minecraft) < parse(module):
        sys.exit(f"The module of another loader supports only {module} and later: {minecraft}")


def upgrade_module(runtime, module, minecraft, loader):
    """Keep the module name and the minimum version."""
    if not is_patchable(module):
        sys.exit(f"The {module} module does not support patch releases")
    current = build_minecraft(runtime, module)
    if parse(minecraft) <= parse(current):
        sys.exit(f"The {runtime} {module} module is already built with {current}")
    for name, version in loader.catalog.items():
        key = f"{name}-{catalog_key(module)}"
        substitute(CATALOG, rf'^{key} = ".+"$', f'{key} = "{version}"')
    if runtime == "Forge":
        raise_pack_format(module, minecraft)


def raise_pack_format(module, minecraft):
    """Change only the max number so that earlier patch releases can still read it."""
    _, data = pack_formats(minecraft)
    substitute(f"Forge/{module}/src/main/resources/pack.mcmeta", r'"max_format": \d+', f'"max_format": {data}')


if __name__ == "__main__":
    main()
