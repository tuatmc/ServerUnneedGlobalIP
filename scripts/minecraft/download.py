"""Downloads from the sources. Failures raise an exception."""

import functools
import json
import urllib.request
import xml.etree.ElementTree as ElementTree

# The Forge source rejects Python's default user agent
HEADERS = {"User-Agent": "minecraft-version-check"}


@functools.cache
def download(url):
    """Return the content as bytes. Each URL is read only once."""
    with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=60) as response:
        return response.read()


def download_json(url):
    """Read JSON."""
    return json.loads(download(url))


def maven_versions(url):
    """Read the version list of maven-metadata.xml."""
    return [node.text for node in ElementTree.fromstring(download(url)).iter("version")]
