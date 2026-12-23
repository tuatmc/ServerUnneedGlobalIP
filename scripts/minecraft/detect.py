#!/usr/bin/env python3
"""Find one Minecraft that a loader supports and this repository does not yet, and print it as `name=value` lines.

Prints nothing if there is none.

Usage: ./scripts/minecraft/detect.py
"""

import json
import subprocess
import sys

from loaders import find_loader
from mojang import releases
from repository import (
    RUNTIMES,
    build_minecraft,
    is_patchable,
    module_name,
    modules,
    newest_module,
    parse,
    series_module,
    series_of,
)


def main():
    check_sources()
    proposals = find_proposals()
    updates = ((runtime, version) for runtime in RUNTIMES for version in find_updates(runtime))
    for runtime, version in updates:
        if not is_blocked(runtime, version, proposals):
            print(f"runtime={runtime}\nversion={version}")
            break


def check_sources():
    """Stop if even a supported version is not found, assuming a source changed its format."""
    for runtime in RUNTIMES:
        current = build_minecraft(runtime, newest_module(runtime))
        if current not in releases() or find_loader(runtime, current) is None:
            sys.exit(f"Cannot read the source data: nothing found for {runtime} {current}")


def find_proposals():
    """Return the PRs from `minecraft/<runtime>/<version>` branches, including closed ones."""
    command = "gh pr list --state all --limit 1000 --json headRefName,isCrossRepository,state"
    listed = subprocess.run(command.split(), check=True, stdout=subprocess.PIPE).stdout
    branches = [(pr["headRefName"].split("/"), pr["state"]) for pr in json.loads(listed) if not pr["isCrossRepository"]]
    return [(*name[1:], state) for name, state in branches if name[0] == "minecraft" and len(name) == 3]


def find_updates(runtime):
    """Return the newest loader-supported version of new series without a module and of patches to series with one."""
    newest = parse(series_of(newest_module(runtime)))
    new_series = [v for v in releases() if parse(series_of(v)) > newest and parse(v) >= parse(module_name(runtime, v))]
    patchable = {series_module(module, runtime) for module in modules(runtime) if is_patchable(module)}
    newest_first = sorted(patchable, key=parse, reverse=True)
    patches = [newer_patches(build_minecraft(runtime, module)) for module in newest_first]
    return filter(None, (newest_supported(runtime, versions) for versions in [new_series, *patches]))


def newer_patches(current):
    """Return releases of the same series as current that are newer than it."""
    return [v for v in releases() if series_of(v) == series_of(current) and parse(v) > parse(current)]


def newest_supported(runtime, versions):
    """Return the newest one a loader supports, or None."""
    return next((v for v in sorted(versions, key=parse, reverse=True) if find_loader(runtime, v)), None)


def is_blocked(runtime, minecraft, proposals):
    """Was this proposed before? For a series with no module yet, also wait for a PR that is fixing shared code."""
    same_series = [proposal for proposal in proposals if series_of(proposal[1]) == series_of(minecraft)]
    if not series_module(minecraft) and any(state == "OPEN" for _, _, state in same_series):
        return True
    own = [version for proposed, version, _ in same_series if proposed == runtime]
    return minecraft in own if series_module(minecraft, runtime) else bool(own)


if __name__ == "__main__":
    main()
