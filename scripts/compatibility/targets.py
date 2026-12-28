"""The game versions to check a module with, from what its gradle.properties declares."""

import re
import sys
from dataclasses import dataclass
from pathlib import Path

sys.path.append(str(Path(__file__).resolve().parents[1] / "minecraft"))
from download import retried
from loaders import find_loader
from modules import Module, is_release, parse
from mojang import releases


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


def is_between(module: Module, version):
    """Is it a Minecraft from the start of the range up to, but without, the newest checked one?"""
    oldest, newest = (parse(_version(module.properties, "minecraft", end)) for end in ("oldest", "newest"))
    return is_release(version) and oldest <= parse(version) < newest


def between(module: Module):
    """Return the Minecraft releases before the newest checked one, from the oldest."""
    return sorted((version for version in retried(releases) if is_between(module, version)), key=parse)


def supported(module: Module):
    """Return the Minecraft releases in the range, up to the newest checked one, from the oldest."""
    return [*between(module), _version(module.properties, "minecraft", "newest")]


def newest_target(module: Module, minecraft):
    """Return the target with the newest loader for a Minecraft, or None if no loader supports it."""
    loader = retried(find_loader, module.runtime, minecraft)
    if loader is None:
        return None
    return Target(module.runtime, minecraft, loader.newest["newestLoader"], loader.newest.get("newestFabricApi"))


def passed_line(jar_name, target: Target):
    """Return the line that stands for a passed check in the artifact checked-versions."""
    return f"{jar_name} {target}"


def _version(properties, name, end):
    """Return the version at one end of a range, or None if the module does not declare the range."""
    if f"{name}Range" not in properties:
        return None
    oldest, newest = re.fullmatch(r"\[([^,]+?)(?:,(.*))?[\])]", properties[f"{name}Range"]).groups()
    if end == "oldest":
        return oldest
    return properties.get(f"newest{name[0].upper()}{name[1:]}") or newest or oldest
