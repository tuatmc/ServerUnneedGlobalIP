#!/usr/bin/env python3
"""Make one loader support a new Minecraft, and print a description.

This raises only the newest versions to check, so the jar stays the same. With --new-module, it adds a module instead, for
when the jar cannot support the new Minecraft.

Usage: ./scripts/minecraft/update.py <Fabric|Forge|NeoForge> <Minecraft version> [--new-module]
"""

import sys

from loaders import find_loader
from modules import RUNTIMES, modules, parse
from mojang import releases
from scaffold import add_module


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
    """Return the module whose range contains the Minecraft or ends before it."""
    older = [module for module in modules(runtime) if parse(module.name) <= parse(minecraft)]
    if not older or older[-1].newest_minecraft is None:
        sys.exit(f"No {runtime} module has an open range before {minecraft}")
    module = older[-1]
    if parse(minecraft) <= parse(module.newest_minecraft):
        sys.exit(f"{module.directory} is already checked with {module.newest_minecraft}. Undo that before adding a module")
    return module


def extend(module, minecraft, loader):
    if not module.ends_after(minecraft):
        sys.exit(f"The range of {module.directory} ends before {minecraft}. Use --new-module")
    module.write(**loader.newest)
    return f"Check {module.directory} with Minecraft {minecraft}."


def split(module, minecraft, loader):
    """Leave the range and the version of the module before the new one to a person."""
    add_module(module, minecraft, loader)
    return f"Add {module.runtime}/{minecraft}, copied from {module.directory}."


if __name__ == "__main__":
    main()
