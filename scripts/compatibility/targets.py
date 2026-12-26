"""The game versions to check a module with, from what its gradle.properties declares."""

import re
import sys
from dataclasses import dataclass
from pathlib import Path

sys.path.append(str(Path(__file__).resolve().parents[1] / "minecraft"))
from modules import Module


@dataclass(frozen=True)
class Target:
    """A Minecraft with a loader."""

    runtime: str
    minecraft: str
    loader: str
    fabric_api: str | None = None

    def __str__(self):
        return "-".join(filter(None, (self.runtime, self.minecraft, self.loader, self.fabric_api)))


def targets(module: Module, end):
    """Return the targets of one end of the ranges, oldest or newest."""
    properties = module.properties
    minecraft, loader, fabric_api = (_version(properties, name, end) for name in ("minecraft", "loader", "fabricApi"))
    result = [Target(module.runtime, minecraft, loader, fabric_api)]
    # Players update the loader separately from the game
    if module.runtime == "Fabric" and end == "oldest":
        result.append(Target(module.runtime, minecraft, _version(properties, "loader", "newest"), fabric_api))
    # Forge for 1.20.1 also runs as NeoForge
    if "neoForgeRange" in properties:
        result.append(Target("NeoForge", "1.20.1", _version(properties, "neoForge", end)))
    return list(dict.fromkeys(result))


def _version(properties, name, end):
    """Return the version at one end of a range, or None if the module does not declare the range."""
    if f"{name}Range" not in properties:
        return None
    oldest, newest = re.fullmatch(r"\[([^,]+?)(?:,(.*))?[\])]", properties[f"{name}Range"]).groups()
    if end == "oldest":
        return oldest
    return properties.get(f"newest{name[0].upper()}{name[1:]}") or newest or oldest
