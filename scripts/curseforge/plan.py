#!/usr/bin/env python3
"""Print the jars to upload to CurseForge and what they are marked with, as a JSON list.

With --since, these are the jars whose version was raised after a commit. With --named, these are the ones in a list such
as "Forge:1.20 java21", whether they were uploaded before or not.

Usage: plan.py --since <commit>
       plan.py --named <modules>
"""

import json
import subprocess
import sys
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parents[1]
sys.path += [str(SCRIPTS / "minecraft"), str(SCRIPTS / "compatibility")]
from changed import git
from modules import DECLARATION, RUNTIMES, modules, named, parse, read
from targets import supported


def main():
    match sys.argv[1:]:
        case ["--since", commit]:
            found = raised_since(commit)
        case ["--named", targets]:
            found = named(targets.split())
        case _:
            sys.exit(__doc__)
    print(json.dumps([upload(module) for module in in_order(found)]))


def raised_since(commit):
    """Return the modules with a higher version than at the commit, or that did not exist there."""
    subprocess.run(["git", "merge-base", "--is-ancestor", commit, "HEAD"], check=True)
    before = {module: declared_at(commit, module) for module in modules()}
    found = [module for module in modules() if is_raised(before[module], module.properties)]
    check_changelogs({module: before[module] for module in found})
    return found


def declared_at(commit, module):
    return read(git("show", f"{commit}:{module.directory}/{DECLARATION}", missing=""))


def is_raised(before, after):
    return "version" not in before or parse(before["version"]) < parse(after["version"])


def check_changelogs(before):
    """Stop if a raised version has no changelog, or still the one of the version before."""
    old = [module.directory for module, properties in before.items()
           if module.properties.get("changelog") in (None, "", properties.get("changelog"))]
    if old:
        sys.exit(f"::error::The version was raised, but not the changelog in gradle.properties: {', '.join(old)}")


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
