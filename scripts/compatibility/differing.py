#!/usr/bin/env python3
"""Print the files that differ between the classes, or the unpacked jar, of the oldest and the newest end of a range.

ModifyArg.at is one @At up to sponge-mixin 0.17.3 of Fabric and a list from 0.17.4. Mixin reads both, so a class is left
out if this is its only difference. Needs JAVA_HOME.

Usage: differing.py <oldest> <newest>
"""

import os
import re
import subprocess
import sys
from pathlib import Path

IGNORED = {"test", "MANIFEST.MF"}
MIXIN = r"org\.spongepowered\.asm\.mixin\.injection\."
# javap prints an annotation twice: in one line with the numbers of the constants, then with their values
LISTED_AT = re.compile(
    r"^( {6}\d+: .*=)\[(@#\d+\([^()]*\))\](.*\n"
    rf" {{8}}{MIXIN}ModifyArg\(\n(?: {{10}}.*\n)*? {{10}}at=)\[(@{MIXIN}At\(\n(?: {{12}}.*\n)* {{10}}\))\]$",
    re.MULTILINE,
)


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    for line in differing(Path(sys.argv[1]), Path(sys.argv[2])):
        print(line)


def differing(oldest, newest):
    before, after = files(oldest), files(newest)
    for name in sorted(before | after):
        if name not in after:
            yield f"{name} (only oldest)"
        elif name not in before:
            yield f"{name} (only newest)"
        elif differ(oldest / name, newest / name):
            yield str(name)


def files(directory):
    names = {path.relative_to(directory) for path in directory.rglob("*") if path.is_file()}
    found = {name for name in names if IGNORED.isdisjoint(name.parts)}
    if not found:
        raise FileNotFoundError(f"There are no files in {directory}")
    return found


def differ(before, after):
    if before.read_bytes() == after.read_bytes():
        return False
    return before.suffix != ".class" or disassemble(before) != LISTED_AT.sub(r"\1\2\3\4", disassemble(after))


def disassemble(file):
    """Return everything in the class, without the three lines about the file itself."""
    javap = Path(os.environ["JAVA_HOME"], "bin/javap")
    command = [javap, "-J-Dstdout.encoding=UTF-8", "-v", "-p", file]
    output = subprocess.run(command, stdout=subprocess.PIPE, encoding="utf-8", check=True).stdout
    return output.split("\n", 3)[3]


if __name__ == "__main__":
    main()
