#!/usr/bin/env python3
"""Check everything that can be checked before the first upload, and print the uploads with their metadata as JSON.

Checks the token, the project ID, the game versions on CurseForge and that every jar is there. Sends nothing.

Usage: prepare.py <directory with the jars> < uploads.json
"""

import json
import sys
from pathlib import Path

import api

sys.path.append(str(Path(__file__).resolve().parents[1] / "minecraft"))
from download import retried


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    uploads = json.load(sys.stdin)
    token, _ = api.credentials()
    check_jars(uploads, Path(sys.argv[1]))
    types, versions = (retried(api.get, token, f"/api/game/{name}") for name in ("version-types", "versions"))
    print(json.dumps(prepared(uploads, group_ids(types, versions))))


def check_jars(uploads, directory):
    missing = [upload["jar"] for upload in uploads if not (directory / upload["jar"]).is_file()]
    if missing:
        sys.exit(f"::error::This run did not build {', '.join(missing)}")


def group_ids(types, versions):
    """Return the IDs of each name by group. The name of a Minecraft also exists for Bukkit plugins and addons."""
    groups = {entry["id"]: group_of(entry["slug"]) for entry in types}
    ids = {}
    for version in versions:
        group = groups.get(version["gameVersionTypeID"])
        ids.setdefault((group, version["name"]), []).append(version["id"])
    return ids


def group_of(slug):
    return "minecraft" if slug.startswith("minecraft-") else slug


def prepared(uploads, ids):
    """Add the metadata to each upload. Stop if CurseForge does not have exactly one ID for a name."""
    wanted = {key for upload in uploads for key in names(upload)}
    unclear = [f"{name} ({group}): {ids.get((group, name), [])}" for group, name in sorted(wanted)
               if len(ids.get((group, name), [])) != 1]
    if unclear:
        sys.exit(f"::error::CurseForge does not have exactly one ID for {', '.join(unclear)}")
    return [{"jar": upload["jar"], "artifact": upload["artifact"], "metadata": metadata(upload, ids)}
            for upload in uploads]


def names(upload):
    """Return the group and the name of everything that the file is marked with."""
    groups = {"minecraft": "minecraft", "modloader": "loaders", "environment": "environments"}
    return [(group, name) for group, key in groups.items() for name in upload[key]]


def metadata(upload, ids):
    result = {
        "changelog": upload["changelog"],
        "changelogType": "text",
        "displayName": upload["jar"],
        "gameVersions": [ids[key][0] for key in names(upload)],
        "releaseType": upload["releaseType"],
    }
    if upload["dependencies"]:
        projects = [{"slug": slug, "type": "requiredDependency"} for slug in upload["dependencies"]]
        result["relations"] = {"projects": projects}
    return result


if __name__ == "__main__":
    main()
