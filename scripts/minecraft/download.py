"""配布元からのダウンロード. 失敗したら例外で終わる."""

import functools
import json
import urllib.request
import xml.etree.ElementTree as ElementTree

# Forgeの配布元は, Pythonの既定の名前を拒否する
HEADERS = {"User-Agent": "minecraft-version-check"}


@functools.cache
def download(url):
    """中身をbytesで返す. 同じURLは1回だけ読む."""
    with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=60) as response:
        return response.read()


def download_json(url):
    """JSONを読む."""
    return json.loads(download(url))


def maven_versions(url):
    """maven-metadata.xmlのバージョンの一覧を読む."""
    return [node.text for node in ElementTree.fromstring(download(url)).iter("version")]
