"""Downloads from the sources. Failures raise an exception."""

import functools
import http.client
import json
import subprocess
import sys
import time
import urllib.request
import xml.etree.ElementTree as ElementTree

# The Forge source rejects Python's default user agent
HEADERS = {"User-Agent": "minecraft-version-check"}
# Installers download too, and an answer that broke off cannot be read
DOWNLOAD_ERRORS = (OSError, http.client.HTTPException, subprocess.SubprocessError, ValueError, ElementTree.ParseError)


def retried(action, *arguments, tries=3, pause=20):
    """Return the result of an action that downloads. Raise its error if every try fails."""
    for remaining in reversed(range(tries)):
        try:
            return action(*arguments)
        except DOWNLOAD_ERRORS as error:
            if not remaining:
                raise
            print(f"Trying again after an error: {error}", file=sys.stderr, flush=True)
            download.cache_clear()
            time.sleep(pause)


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
