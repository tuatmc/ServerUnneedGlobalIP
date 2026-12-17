"""Mojangが配るMinecraftの情報."""

import io
import json
import zipfile
from datetime import datetime

from download import download, download_json

MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"


def release_dates():
    """正式リリースと, その公開日時を返す."""
    return {
        entry["id"]: datetime.fromisoformat(entry["releaseTime"])
        for entry in download_json(MANIFEST)["versions"]
        if entry["type"] == "release"
    }


def pack_formats(minecraft):
    """リソースパックとデータパックの形式の番号を返す."""
    with zipfile.ZipFile(io.BytesIO(_server_jar(minecraft))) as jar:
        pack = json.loads(jar.read("version.json"))["pack_version"]
    return pack["resource_major"], pack["data_major"]


def _server_jar(minecraft):
    entries = download_json(MANIFEST)["versions"]
    url = next(entry["url"] for entry in entries if entry["id"] == minecraft)
    return download(download_json(url)["downloads"]["server"]["url"])
