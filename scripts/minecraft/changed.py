#!/usr/bin/env python3
"""Print the modules to build for the changes between two commits, as a JSON list for a job matrix.

With --all, print every module. With --named, print those of a list such as "Forge:1.20 java21". With --unraised, print
the directories of the modules whose jar can change although their version stays.

Usage: changed.py --all
       changed.py --named <modules>
       changed.py [--unraised] <base> <head>
"""

import json
import re
import subprocess
import sys

from modules import DECLARATION, RUNTIMES, modules, named, read

# Nothing to build
UNRELATED = re.compile(
    r"(docs|config)/|scripts/(?!compatibility/)|\.github/(?!workflows/build\.yml|actions/)|core/[^/]+/src/test/"
    r"|icon/(?!icon\.png$)|[^/]+\.md$|(renovate\.json|mise\.toml|\.gitignore|\.gitattributes)$"
)
# Built, but not a part of the jar
ONLY_CHECKS = re.compile(r"(scripts|\.github)/|[^/]+/[^/]+/src/test/")


def main():
    match sys.argv[1:]:
        case ["--all"]:
            print_modules(modules())
        case ["--named", targets]:
            print_modules(named(targets.split()))
        case ["--unraised", base, head]:
            print("\n".join(unraised(base, head)))
        case [base, head] if not base.startswith("--"):
            print_modules(affected(changed_files(base, head)))
        case _:
            sys.exit(__doc__)


def print_modules(found):
    print_matrix(job(module) for module in found)


def job(module, **more):
    """Return the matrix values of build.yml for a module."""
    return {"runtime": module.runtime, "minecraft": module.name, **more}


def print_matrix(jobs):
    print(json.dumps(list(jobs), separators=(",", ":")))


def changed_files(base, head):
    """Return the changed files that a build can depend on. A moved file counts at both places."""
    files = git("diff", "--name-only", "--no-renames", base, head).splitlines()
    return [file for file in files if not UNRELATED.match(file)]


def affected(files):
    return [module for module in modules() if any(affects(file, module) for file in files)]


def affects(file, module):
    """Does the module read the file? A file that belongs to no module or core in particular counts for all."""
    top, *rest = file.split("/")
    if top not in ("core", *RUNTIMES):
        return True
    if top not in ("core", module.runtime):
        return False
    belongs_to_one = re.match(r"java\d|\d", rest[0])
    return not belongs_to_one or rest[0] in (module.name, module.properties["core"])


def unraised(base, head):
    files = [file for file in changed_files(base, head) if not ONLY_CHECKS.match(file)]
    return [module.directory for module in affected(files) if is_unraised(module, files, base, head)]


def is_unraised(module, files, base, head):
    declaration = f"{module.directory}/{DECLARATION}"
    before, after = (read(git("show", f"{commit}:{declaration}", missing="")) for commit in (base, head))
    if before.get("version") != after["version"]:
        return False
    is_same_jar = jar_properties(before) == jar_properties(after)
    return any(affects(file, module) for file in files if file != declaration or not is_same_jar)


def jar_properties(properties):
    """Leave out what does not go into the jar: the newest versions, which are only checked, and the changelog."""
    return {name: value for name, value in properties.items() if not name.startswith(("newest", "changelog"))}


def git(*arguments, missing=None):
    """Return the output, or missing if it is given and the command fails."""
    errors = None if missing is None else subprocess.DEVNULL
    result = subprocess.run(["git", *arguments], stdout=subprocess.PIPE, stderr=errors, text=True, check=missing is None)
    return missing if result.returncode else result.stdout


if __name__ == "__main__":
    main()
