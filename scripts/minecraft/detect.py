#!/usr/bin/env python3
"""Find one Minecraft that a loader supports and this repository does not check yet, and print it as `name=value` lines.

Prints nothing if there is none.

Usage: ./scripts/minecraft/detect.py
"""

import json
import subprocess
import sys

from loaders import find_loader
from modules import RUNTIMES, modules, parse
from mojang import releases


def main():
    check_sources()
    proposals = find_proposals()
    updates = ((runtime, version) for runtime in RUNTIMES for version in find_updates(runtime, proposals))
    for runtime, version in updates:
        print(f"runtime={runtime}\nversion={version}")
        break


def check_sources():
    """Stop if even a supported version is not found, assuming a source changed its format."""
    for runtime in RUNTIMES:
        current = modules(runtime)[-1].newest_minecraft
        if current not in releases() or find_loader(runtime, current) is None:
            sys.exit(f"Cannot read the source data: nothing found for {runtime} {current}")


def find_proposals():
    """Return the runtimes and versions of the PRs from `minecraft/<runtime>/<version>`, including closed ones."""
    command = "gh pr list --state all --limit 1000 --json headRefName,isCrossRepository"
    listed = subprocess.run(command.split(), check=True, stdout=subprocess.PIPE).stdout
    branches = [pr["headRefName"].split("/") for pr in json.loads(listed) if not pr["isCrossRepository"]]
    return [(runtime, version) for top, runtime, version in filter(lambda b: len(b) == 3, branches) if top == "minecraft"]


def find_updates(runtime, proposals):
    """Return the versions to propose: those inside a range first, then the one after the last range."""
    proposed = [version for owner, version in proposals if owner == runtime]
    growing = [module for module in reversed(modules(runtime)) if module.newest_minecraft]
    inside = [newest_supported(runtime, unchecked(module)) for module in growing]
    after = newest_supported(runtime, [v for v in releases() if parse(v) >= parse(growing[0].end)])
    # A person is fixing an earlier PR for the same drop or has declined it, so the patches of that drop wait
    is_waiting = after and any(is_same_drop(after, version) for version in proposed)
    return [v for v in inside if v and v not in proposed] + [v for v in [after] if v and not is_waiting]


def unchecked(module):
    """Return the releases in the range of a module that are newer than the newest checked one."""
    return [v for v in releases() if parse(module.newest_minecraft) < parse(v) < parse(module.end)]


def newest_supported(runtime, versions):
    """Return the newest one a loader supports, or None."""
    return next((v for v in sorted(versions, key=parse, reverse=True) if find_loader(runtime, v)), None)


def is_same_drop(one, other):
    return one.split(".")[:2] == other.split(".")[:2]


if __name__ == "__main__":
    main()
