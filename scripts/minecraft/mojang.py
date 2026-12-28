"""Minecraft data published by Mojang."""

import io
import json
import sys
import zipfile
from datetime import datetime

from download import download, download_json
from modules import is_release

MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"


def releases():
    """Return the release versions. Stop if one is not a plain version."""
    found = [entry["id"] for entry in download_json(MANIFEST)["versions"] if entry["type"] == "release"]
    unknown = [version for version in found if not is_release(version)]
    if unknown:
        sys.exit(f"Not Minecraft versions: {unknown}")
    return found


def release_time(minecraft):
    """Return when Mojang released a version, with its time zone, or None if Mojang does not list it."""
    entry = _entry(minecraft)
    return entry and datetime.fromisoformat(entry["releaseTime"])


def resource_format(minecraft):
    """Return the resource pack format, which is lower than the one of data packs."""
    with zipfile.ZipFile(io.BytesIO(_server_jar(minecraft))) as jar:
        return int(json.loads(jar.read("version.json"))["pack_version"]["resource_major"])


def _server_jar(minecraft):
    return download(download_json(_entry(minecraft)["url"])["downloads"]["server"]["url"])


def _entry(minecraft):
    return next((entry for entry in download_json(MANIFEST)["versions"] if entry["id"] == minecraft), None)
