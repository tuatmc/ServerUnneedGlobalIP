#!/usr/bin/env python3
"""Find one Minecraft that a loader supports and this repository does not check yet, and print it as `name=value` lines.

Prints nothing if there is none.

Usage: ./scripts/minecraft/detect.py
"""

import json
import subprocess
import sys

from loaders import find_loader
from modules import RUNTIMES, is_release, modules, parse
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
    proposals = [branch[1:] for branch in branches if branch[0] == "minecraft" and len(branch) == 3]
    return [(runtime, version) for runtime, version in proposals if is_release(version)]


def find_updates(runtime, proposals):
    """Return the versions to propose, at most one for each module that can contain new releases."""
    proposed = [version for owner, version in proposals if owner == runtime]
    growing = [module for module in reversed(modules(runtime)) if module.newest_minecraft]
    newest = [newest_supported(runtime, untried(module, proposed)) for module in growing]
    return [version for version in newest if version]


def untried(module, proposed):
    """Return the releases in the range of a module that are newer than the newest checked one.

    Stop at a release that was proposed but not merged, because the range has to end there if the jar does not work.
    """
    checked = parse(module.newest_minecraft)
    waiting = [parse(version) for version in proposed if parse(version) > checked]
    newer = [version for version in releases() if parse(version) > checked and module.ends_after(version)]
    return [version for version in newer if all(parse(version) < other for other in waiting)]


def newest_supported(runtime, versions):
    """Return the newest one a loader supports, or None."""
    return next((v for v in sorted(versions, key=parse, reverse=True) if find_loader(runtime, v)), None)


if __name__ == "__main__":
    main()
