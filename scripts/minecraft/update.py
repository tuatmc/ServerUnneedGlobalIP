#!/usr/bin/env python3
"""Make one loader support a new Minecraft, and print a description.

Inside the range of a module, this raises only the newest versions to check. After the last range, it also widens the
range, there and in the tables of usage.md. With --new-module, it adds a module instead, for when the jar cannot support
the new Minecraft.

Usage: ./scripts/minecraft/update.py <Fabric|Forge|NeoForge> <Minecraft version> [--new-module]
"""

import sys

from loaders import find_loader
from modules import RUNTIMES, drop_after, modules, parse, raised
from mojang import pack_formats, releases
from scaffold import add_module
from usage import show_widened


def main():
    runtime, minecraft, *options = sys.argv[1:] if len(sys.argv) > 2 else [None, None]
    if runtime not in RUNTIMES or options not in ([], ["--new-module"]):
        sys.exit(__doc__)
    loader = find_loader(runtime, minecraft)
    if minecraft not in releases() or loader is None:
        sys.exit(f"{runtime} does not support Minecraft release {minecraft}")

    module = find_module(runtime, minecraft)
    summary = (split if options else extend)(module, minecraft, loader)
    print(f"{summary} {loader.description}")


def find_module(runtime, minecraft):
    """Return the module whose range contains the Minecraft or can be widened to it."""
    older = [module for module in modules(runtime) if parse(module.name) <= parse(minecraft)]
    if not older or older[-1].newest_minecraft is None:
        sys.exit(f"No {runtime} module has an open range before {minecraft}")
    module = older[-1]
    if parse(minecraft) <= parse(module.newest_minecraft):
        sys.exit(f"{module.directory} is already checked with {module.newest_minecraft}. Undo that before adding a module")
    return module


def extend(module, minecraft, loader):
    is_in_range = parse(minecraft) < parse(module.end)
    if not is_in_range:
        widen(module, minecraft)
    module.write(**loader.newest)
    return f"{'Check' if is_in_range else 'Widen the range of'} {module.directory} with Minecraft {minecraft}."


def widen(module, minecraft):
    change_range(module, drop_after(minecraft))
    show_widened(module, minecraft)
    if module.runtime == "Forge":
        _, data = pack_formats(minecraft)
        module.set_pack_formats(max_format=data)


def split(module, minecraft, loader):
    """Leave the module as it is, unless its range contains the Minecraft."""
    if parse(minecraft) < parse(module.end):
        change_range(module, minecraft)
    add_module(module, minecraft, loader)
    return f"Add {module.runtime}/{minecraft}, copied from {module.directory}."


def change_range(module, end):
    """Change where the range ends. This changes the jar, so raise its version too."""
    module.write(minecraftRange=f"[{module.name},{end})", version=raised(module.properties["version"], 2))


if __name__ == "__main__":
    main()
