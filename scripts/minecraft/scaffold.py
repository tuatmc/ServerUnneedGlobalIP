"""Create a module by copying another one of the same runtime."""

import subprocess
import sys

from modules import ROOT, Module, drop_after, parse
from mojang import pack_formats


def add_module(previous, minecraft, loader):
    """Copy a module for the Minecraft at which its range has to end."""
    module = Module(previous.runtime, minecraft)
    copy_directory(previous.directory, module.directory)
    properties = declare(previous, minecraft, loader)
    module.declaration.write_text("".join(f"{name}={value}\n" for name, value in properties.items()))
    if module.runtime == "Forge":
        resource, data = pack_formats(minecraft)
        module.set_pack_formats(min_format=resource, max_format=data)


def copy_directory(source, target):
    """Copy only the files tracked by Git, to leave out build results and the like."""
    listed = subprocess.run(["git", "ls-files", "-z", source], cwd=ROOT, check=True, capture_output=True, text=True)
    files = listed.stdout.split("\0")[:-1]
    if not files:
        sys.exit(f"No files in {source}")
    for file in files:
        copied = ROOT / target / file.removeprefix(f"{source}/")
        copied.parent.mkdir(parents=True, exist_ok=True)
        copied.write_bytes((ROOT / file).read_bytes())


def declare(previous, minecraft, loader):
    """Return the properties. The found loader is the minimum until an older one is confirmed to work."""
    kept = {name: value for name, value in previous.properties.items() if not name.startswith("oldestBuildable")}
    version = f"{parse(kept['version'])[0]}.0.0"
    ranges = {"minecraftRange": f"[{minecraft},{drop_after(minecraft)})", "loaderRange": from_newest(loader, "Loader")}
    if "fabricApiRange" in kept:
        ranges["fabricApiRange"] = from_newest(loader, "FabricApi")
    return {**kept, "version": version, **ranges, **loader.newest}


def from_newest(loader, name):
    return f"[{loader.newest[f'newest{name}']},)"
