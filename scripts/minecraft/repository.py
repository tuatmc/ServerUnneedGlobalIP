"""The Minecraft versions this repository supports."""

import re
import sys
import tomllib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RUNTIMES = ("Fabric", "Forge", "NeoForge")
CATALOG = "gradle/libs.versions.toml"
ANY_RUNTIME = f"(?:{'|'.join(RUNTIMES)})"


def parse(version):
    """Make a version comparable. Fails if it is not in release form."""
    return tuple(int(number) for number in version.split("."))


def series_of(version):
    """Return the series of a version: 26.4 for 26.4.1."""
    return ".".join(version.split(".")[:2])


def modules(runtime=ANY_RUNTIME):
    """Return the versions that have a module for the runtime, or for any runtime if omitted."""
    settings = (ROOT / "settings.gradle.kts").read_text()
    return set(re.findall(rf'^include\(":{runtime}:(.+)"\)$', settings, re.MULTILINE))


def newest_module(runtime):
    """Return the newest version that has a module."""
    return max(modules(runtime), key=parse)


def series_module(minecraft, runtime=ANY_RUNTIME):
    """Return the newest module of the same series as minecraft, or None."""
    same_series = [module for module in modules(runtime) if series_of(module) == series_of(minecraft)]
    return max(same_series, key=parse, default=None)


def is_patchable(module):
    """Can the module support patch releases? 1.21.x versions are incompatible even if only the last number differs."""
    return not module.startswith("1.")


def module_name(runtime, minecraft):
    """Return the module name for minecraft. Follow other runtimes if this one has no module of the series."""
    return series_module(minecraft, runtime) or series_module(minecraft) or minecraft


def build_minecraft(runtime, module):
    """Return the Minecraft a module is built with. NeoForge versions start with the three Minecraft numbers."""
    versions = tomllib.loads((ROOT / CATALOG).read_text())["versions"]
    if runtime == "NeoForge":
        return ".".join(versions[f"neoforge-{catalog_key(module)}"].split(".")[:3]).removesuffix(".0")
    return versions[f"{runtime.lower()}-minecraft-{catalog_key(module)}"]


def catalog_key(module):
    """Return the name used in libs.versions.toml: mc264 for 26.4."""
    return f"mc{module.replace('.', '')}"


def substitute(path, pattern, replacement):
    """Replace exactly one match. Any other count means the file changed its form, so stop."""
    file = ROOT / path
    text, replaced = re.subn(pattern, replacement, file.read_text(), flags=re.MULTILINE)
    if replaced != 1:
        sys.exit(f"Unexpected form of {path}: {replaced} matches of {pattern} instead of 1")
    file.write_text(text)
