"""The versions that the modules had on main, read from Git."""

import re
import subprocess
import sys
from pathlib import Path

sys.path.append(str(Path(__file__).resolve().parents[1] / "minecraft"))
from changed import git
from modules import DECLARATION, modules, parse, read


def raised_since(commit):
    """Return the modules to upload, and those that are only higher than at the commit and had that version before.

    The latter can be on CurseForge, such as after a revert.
    """
    subprocess.run(["git", "merge-base", "--is-ancestor", commit, "HEAD"], check=True)
    known = versions_until(commit)
    before = {module: declared_at(commit, module) for module in modules()}
    higher = [module for module in modules() if is_higher(module, before[module])]
    raised = [module for module in higher if version(module) > max(known.get(module.directory, [()]))]
    check_changelogs({module: before[module] for module in raised})
    return raised, [module for module in higher if module not in raised]


def versions_until(commit):
    """Return every version that each module directory had in the commits of main up to this one."""
    files = f":(top,glob)*/*/{DECLARATION}"
    log = git("log", "--first-parent", "-p", "-U0", "--no-renames", "--dst-prefix=b/", "--format=", commit, "--", files)
    found = {}
    for line in log.splitlines():
        if file := re.fullmatch(rf"\+\+\+ b/(.+)/{re.escape(DECLARATION)}", line):
            directory = file[1]
        elif added := re.fullmatch(r"\+version=([\d.]+)", line):
            found.setdefault(directory, []).append(parse(added[1]))
    return found


def version(module):
    return parse(module.properties["version"])


def declared_at(commit, module):
    return read(git("show", f"{commit}:{module.directory}/{DECLARATION}", missing=""))


def is_higher(module, before):
    return "version" not in before or version(module) > parse(before["version"])


def check_changelogs(before):
    """Stop if a raised version has no changelog, or still the one of the version before."""
    old = [module.directory for module, properties in before.items()
           if module.properties.get("changelog") in (None, "", properties.get("changelog"))]
    if old:
        sys.exit(f"::error::The version was raised, but not the changelog in gradle.properties: {', '.join(old)}")
