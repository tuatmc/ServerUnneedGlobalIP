"""The files on CurseForge that can get more Minecraft versions.

They are in files.json on a branch of its own, because the upload API cannot list files.
"""

import base64
import json
import os
import subprocess
import sys
from pathlib import Path

sys.path.append(str(Path(__file__).resolve().parents[1] / "minecraft"))
from download import retried

BRANCH = "curseforge-files"
NAME = "files.json"
PLACE = f"{NAME} on the branch {BRANCH}"


def read():
    """Return the entries by the directory of the module."""
    return retried(read_once)[0]


def write(directory, change, message):
    """Replace an entry by what change makes of it. Every try reads it again, which also solves a conflict."""
    retried(write_once, directory, change, message)


def read_once():
    """Return the entries and the hash of the file."""
    answer = request(f"{NAME}?ref={BRANCH}")
    return json.loads(base64.b64decode(answer["content"])), answer["sha"]


def write_once(directory, change, message):
    entries, sha = read_once()
    entries[directory] = change(entries.get(directory))
    content = base64.b64encode(text(entries).encode()).decode()
    body = {"branch": BRANCH, "message": message, "content": content, "sha": sha}
    request(NAME, "-X", "PUT", "--input", "-", body=json.dumps(body))


def request(path, *options, body=None):
    command = ["gh", "api", f"repos/{os.environ['GITHUB_REPOSITORY']}/contents/{path}", *options]
    return json.loads(subprocess.run(command, input=body, check=True, stdout=subprocess.PIPE, text=True).stdout)


def text(entries):
    lines = (f"  {line(directory, entry)}" for directory, entry in entries.items())
    return "{\n" + ",\n".join(lines) + "\n}\n"


def line(directory, entry):
    return f"{json.dumps(directory)}: {json.dumps(entry)}"
