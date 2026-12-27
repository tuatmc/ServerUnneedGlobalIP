#!/usr/bin/env python3
"""Print the jars to upload to CurseForge and what they are marked with, as a JSON list.

With --since, these are the jars whose version was raised after a commit. With --release, the commit comes from the
earlier runs of the workflow. If a person started the run, these are the listed jars instead, such as "Forge:1.20 java21".

Usage: plan.py --since <commit>
       plan.py --release <modules>   (in GitHub Actions, with GH_TOKEN)
"""

import json
import sys
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parents[1]
sys.path += [str(SCRIPTS / "minecraft"), str(SCRIPTS / "compatibility")]
from changed import git
from history import base_commit, is_by_hand, own_run
from modules import RUNTIMES, named, parse
from notice import BY_HAND, warn
from targets import supported
from versions import raised_since, versions_until


def main():
    match sys.argv[1:]:
        case ["--since", commit]:
            found = automatic(commit)
        case ["--release", targets]:
            found = release(own_run(), named(targets.split()))
        case _:
            sys.exit(__doc__)
    print(json.dumps([upload(module) for module in in_order(found)]))


def release(own, listed):
    commit, is_certain = base_commit(own, git("rev-list", "--first-parent", "HEAD").split())
    print(f"::notice::Compared the versions with {commit}", file=sys.stderr)
    if is_by_hand(own):
        return by_hand(listed, commit)
    if not is_certain and versions_until(commit):
        warn(f"GitHub does not show whether the jars up to {commit} were uploaded, so they count as uploaded. {BY_HAND}")
    return automatic(commit)


def automatic(commit):
    raised, again = raised_since(commit)
    if again:
        warn(f"Not uploaded, because the version was there before {commit}: {targets_of(again)}. {BY_HAND}")
    return raised


def by_hand(listed, commit):
    """Refuse the jars that the next automatic run uploads, so that they are not uploaded twice."""
    if not listed:
        warn("Nothing is uploaded, because this run was started by hand without a list of jars.")
    waiting = [module for module in listed if module in raised_since(commit)[0]]
    if waiting:
        sys.exit(f"::error::The next automatic run uploads {targets_of(waiting)}, so do not upload them by hand. Re-run "
                 "the failed run of the newest commit of main, or push the fix.")
    return listed


def targets_of(found):
    return ", ".join(module.target for module in found)


def in_order(found):
    """The website shows the last upload first, so start with the oldest Minecraft."""
    return sorted(found, key=lambda module: (parse(module.name), RUNTIMES.index(module.runtime)))


def upload(module):
    properties = module.properties
    return {
        "jar": module.jar_name,
        "artifact": f"jar-{module.runtime}-{module.name}",
        "minecraft": supported(module),
        "loaders": [module.runtime, *(["NeoForge"] if "neoForgeRange" in properties else [])],
        "environments": ["Client", "Server"],
        "dependencies": ["fabric-api"] if module.runtime == "Fabric" else [],
        "releaseType": "release",
        "changelog": properties["changelog"],
    }


if __name__ == "__main__":
    main()
