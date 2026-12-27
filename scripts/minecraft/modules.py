"""The modules and what their gradle.properties declare."""

import re
import sys
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RUNTIMES = ("Fabric", "Forge", "NeoForge")
DECLARATION = "gradle.properties"


def is_release(version):
    """Is it a plain version such as 26.4.1? Anything else must not get into a file or the output."""
    return re.fullmatch(r"[0-9]+(\.[0-9]+)+", version) is not None


def parse(version):
    """Make a release version comparable."""
    return tuple(int(number) for number in version.split("."))


def read(text):
    """Return the properties of a gradle.properties file."""
    return dict(line.split("=", 1) for line in text.splitlines() if "=" in line and not line.startswith("#"))


def substitute(file, pattern, replacement):
    """Replace exactly one match. Any other count means the file changed its form, so stop."""
    text, replaced = re.subn(pattern, lambda _: replacement, file.read_text(encoding="utf-8"), flags=re.MULTILINE)
    if replaced != 1:
        raise SystemExit(f"{file}: {replaced} matches of {pattern} instead of 1")
    file.write_text(text, encoding="utf-8")


@dataclass(frozen=True)
class Module:
    """A module, which builds one jar."""

    runtime: str
    name: str

    @property
    def directory(self):
        return f"{self.runtime}/{self.name}"

    @property
    def target(self):
        """The name in commands."""
        return f"{self.runtime}:{self.name}"

    @property
    def declaration(self):
        return ROOT / self.directory / DECLARATION

    @property
    def properties(self):
        return read(self.declaration.read_text())

    @property
    def jar_name(self):
        """The file name, as gradle/mod.gradle.kts sets it."""
        return f"serverunneedglobalip-{self.name}-{self.properties['version']}-{self.runtime.lower()}.jar"

    @property
    def newest_minecraft(self):
        """The newest Minecraft that is checked, or None if the range is closed."""
        return self.properties.get("newestMinecraft")

    @property
    def end(self):
        """The Minecraft at which an open range ends, or None without an upper limit. It is not in the range."""
        return self.properties["minecraftRange"].strip("[)").split(",")[-1] or None

    def ends_after(self, minecraft):
        """Does an open range end after the Minecraft, or never?"""
        return self.end is None or parse(minecraft) < parse(self.end)

    def write(self, **values):
        """Replace the values of existing properties."""
        for name, value in values.items():
            substitute(self.declaration, rf"^{name}=.*$", f"{name}={value}")

    def set_min_format(self, number):
        """Replace the oldest pack format. Only Forge has the file."""
        substitute(ROOT / self.directory / "src/main/resources/pack.mcmeta", r'"min_format": \d+', f'"min_format": {number}')


def modules(runtime=None):
    """Return the modules of a runtime, or all of them, from the oldest Minecraft to the newest."""
    runtimes = [runtime] if runtime else RUNTIMES
    found = [Module(r, file.parent.name) for r in runtimes for file in (ROOT / r).glob(f"*/{DECLARATION}")]
    return sorted(found, key=lambda module: (RUNTIMES.index(module.runtime), parse(module.name)))


def named(targets):
    """Return the modules that a target names, by their core or by themselves, such as java21 or Fabric:26.4."""
    names = {module: {module.properties["core"], module.target} for module in modules()}
    unknown = set(targets) - set().union(*names.values())
    if unknown:
        sys.exit(f"Unknown: {', '.join(sorted(unknown))}")
    return [module for module, own in names.items() if own & set(targets)]


def new_range(runtime, minecraft):
    """Return the range of a new module: up to the next module, or without an upper limit if it is the newest one."""
    newer = [module.name for module in modules(runtime) if parse(module.name) > parse(minecraft)]
    return f"[{minecraft},{newer[0] if newer else ''})"


def new_version(previous):
    """Return the version of a new module: a.b.0 with the a.b of the module before it."""
    return ".".join([*previous.properties["version"].split(".")[:2], "0"])
