"""The modules and what their gradle.properties declare."""

import re
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RUNTIMES = ("Fabric", "Forge", "NeoForge")
DECLARATION = "gradle.properties"


def parse(version):
    """Make a release version comparable."""
    return tuple(int(number) for number in version.split("."))


def read(text):
    """Return the properties of a gradle.properties file."""
    return dict(line.split("=", 1) for line in text.splitlines() if "=" in line and not line.startswith("#"))


@dataclass(frozen=True)
class Module:
    """A module, which builds one jar."""

    runtime: str
    name: str

    @property
    def directory(self):
        return f"{self.runtime}/{self.name}"

    @property
    def declaration(self):
        return ROOT / self.directory / DECLARATION

    @property
    def properties(self):
        return read(self.declaration.read_text())

    def write(self, **values):
        """Replace the values of existing properties."""
        text = self.declaration.read_text()
        for name, value in values.items():
            text, replaced = re.subn(rf"^{name}=.*$", f"{name}={value}", text, flags=re.MULTILINE)
            if replaced != 1:
                raise SystemExit(f"{self.directory}: {replaced} lines of {name} instead of 1")
        self.declaration.write_text(text)


def modules(runtime=None):
    """Return the modules of a runtime, or all of them, from the oldest Minecraft to the newest."""
    runtimes = [runtime] if runtime else RUNTIMES
    found = [Module(r, file.parent.name) for r in runtimes for file in (ROOT / r).glob(f"*/{DECLARATION}")]
    return sorted(found, key=lambda module: (RUNTIMES.index(module.runtime), parse(module.name)))
