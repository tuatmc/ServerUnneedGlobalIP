#!/usr/bin/env python3
"""Add the Minecraft versions that main declares to the files that are already on CurseForge.

Goes through files.json and changes only files whose jar would still be the same. One failure does not stop the others.

Usage: add_versions.py   (in GitHub Actions, with GH_TOKEN, CURSEFORGE_TOKEN and CURSEFORGE_PROJECT_ID)
"""

import functools
import re
import sys
from datetime import UTC, datetime, timedelta

import api
import files
import plan
import prepare
from changed import ONLY_CHECKS, changed_files, git, is_unraised
from download import DOWNLOAD_ERRORS
from history import STORED
from modules import modules, parse
from mojang import release_time
from send import send_for_id
from versions import declared_at

# A new Minecraft often needs newer tools. jsch and night-config are in the same file but also in the jars, so a change of
# them is not noticed here
TOOLS = re.compile(r"gradle/(libs\.versions\.toml$|wrapper/)|gradlew")
# CurseForge lists a new Minecraft some hours after its release
LISTED_AFTER = timedelta(days=3)
FIELDS = ("version", "file", "minecraft", "commit")
UNKNOWN_ID = ("The file ID is not known. If Release has not uploaded this jar yet, finish that first. Otherwise enter the "
              f"jar in {files.PLACE}, with the ID and the versions in the Files tab and the commit it was built from.")
BY_HAND = f'If the website shows the version, add it to "minecraft" in {files.PLACE}.'


def main():
    entries = files.read()
    growing = [module for module in modules() if module.newest_minecraft]
    errors = [error for module in growing for error in update(module, entries.get(module.directory))]
    if errors:
        sys.exit(1)


def update(module, entry):
    """Add what the file of a module lacks. Return the errors, which are also shown."""
    try:
        return [show("error", module, error) for error in add_missing(module, entry)]
    except DOWNLOAD_ERRORS as error:
        return [show("error", module, f"The next run tries again after this error: {error}")]


def show(kind, module, text):
    print(f"::{kind}::{module.jar_name}: {text}", flush=True)
    return text


def add_missing(module, entry):
    """Add what is missing if it is certain that the jar on CurseForge works with it. Return the errors."""
    if entry and (lacking := [field for field in FIELDS if field not in entry]):
        return [f"The entry in {files.PLACE} lacks {', '.join(lacking)}. Enter it as in the other entries."]
    if not entry or entry["version"] != module.properties["version"]:
        return [UNKNOWN_ID]
    marks = plan.upload(module)
    missing = [version for version in marks["minecraft"] if version not in entry["minecraft"]]
    if not missing:
        return []
    if not is_built_from(module, entry["commit"]):
        return [f"At the \"commit\" {entry['commit']} in {files.PLACE}, this jar does not have the version "
                f"{entry['version']}. Enter the hash of the commit of main that the uploaded jar was built from."]
    if is_changed(module, entry["commit"]):
        return [changed_code(module, missing)]
    listed, errors = split(module, missing)
    return errors + (add(module, entry, marks, listed) if listed else [])


def is_built_from(module, commit):
    """Can the jar come from the commit? The name of a branch is none, because it moves on."""
    is_hash = re.fullmatch(r"[0-9a-f]{7,40}", commit)
    return is_hash and declared_at(commit, module).get("version") == module.properties["version"]


def is_changed(module, commit):
    """Did anything that goes into the jar change after the commit?"""
    changed = [file for file in changed_files(commit, "HEAD") if not ONLY_CHECKS.match(file) and not TOOLS.match(file)]
    return is_unraised(module, changed, commit, "HEAD")


def changed_code(module, missing):
    return (f"Minecraft {', '.join(missing)} is not added, because the code changed after the upload. Raise c of "
            f"{module.target}. If the change does not matter for Minecraft, set \"commit\" in {files.PLACE} to "
            f"{git('rev-parse', 'HEAD').strip()}.")


def split(module, missing):
    """Return the versions with one ID on CurseForge, and the errors for the others."""
    listed, errors = [], []
    for version in missing:
        found = curseforge_ids().get(("minecraft", version), [])
        if len(found) == 1:
            listed.append(version)
        elif found:
            errors.append(f"CurseForge has several IDs for Minecraft {version}: {found}")
        elif (released := release_time(version)) is None:
            errors.append(f"Neither Mojang nor CurseForge lists Minecraft {version}. Correct newestMinecraft of "
                          f"{module.target}.")
        elif datetime.now(UTC) - released < LISTED_AFTER:
            show("notice", module, f"CurseForge does not list Minecraft {version} yet. A later run adds it.")
        else:
            errors.append(f"CurseForge still does not list Minecraft {version}.")
    return listed, errors


@functools.cache
def curseforge_ids():
    return prepare.read_ids(api.credentials()[0])


def add(module, entry, marks, listed):
    """Send all marks, because CurseForge does not say whether they replace the old ones. Return the errors."""
    marks = {**marks, "minecraft": sorted({*entry["minecraft"], *listed}, key=parse)}
    if unclear := prepare.without_one_id(prepare.names(marks), curseforge_ids()):
        return [f"CurseForge does not have exactly one ID for {', '.join(unclear)}"]
    metadata = {"fileID": entry["file"], "gameVersions": prepare.game_versions(marks, curseforge_ids())}
    result, message, file = send_for_id(lambda: api.post_metadata(*api.credentials(), metadata))
    if result != STORED or file != entry["file"]:
        return [f"CurseForge did not confirm Minecraft {', '.join(listed)} for file {entry['file']}: {message}. {BY_HAND}"]
    change = f"Add Minecraft {', '.join(listed)} to {module.jar_name}"
    files.write(module.directory, lambda old: {**old, "minecraft": marks["minecraft"]}, change)
    show("notice", module, f"Added Minecraft {', '.join(listed)} to file {file}")
    return []


if __name__ == "__main__":
    main()
