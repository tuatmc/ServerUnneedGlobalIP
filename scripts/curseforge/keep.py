#!/usr/bin/env python3
"""Keep the ID of an uploaded file, so that add_versions.py can add Minecraft versions to it.

Does nothing for a jar whose range is closed.

Usage: keep.py <jar> <file ID>   (in GitHub Actions, with GH_TOKEN and MINECRAFT)
"""

import json
import os
import sys

import files
from download import DOWNLOAD_ERRORS
from modules import modules, parse


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    jar, file = sys.argv[1], int(sys.argv[2])
    module = next(module for module in modules() if module.jar_name == jar)
    if module.newest_minecraft:
        keep(module, new_entry(module, file))


def new_entry(module, file):
    return {
        "version": module.properties["version"],
        "file": file,
        "minecraft": json.loads(os.environ["MINECRAFT"]),
        "commit": os.environ["GITHUB_SHA"],
    }


def keep(module, entry):
    try:
        files.write(module.directory, lambda old: replaced(old, entry), f"Keep the file ID of {module.jar_name}")
    except DOWNLOAD_ERRORS as error:
        sys.exit(f"::error::The jar is stored, but its file ID is not kept ({error}). Put this entry into {files.PLACE}: "
                 f"{files.line(module.directory, entry)}")


def replaced(old, entry):
    """Return the new entry. Stop if the old one has a higher version."""
    if old and parse(old["version"]) > parse(entry["version"]):
        sys.exit(f"::error::The file ID is not kept, because {files.PLACE} already has the version {old['version']}")
    return entry


if __name__ == "__main__":
    main()
