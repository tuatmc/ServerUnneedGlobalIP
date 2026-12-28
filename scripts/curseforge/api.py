"""The upload API of CurseForge.

https://support.curseforge.com/en/support/solutions/articles/9000197321-curseforge-upload-api
"""

import json
import os
import re
import secrets
import sys
from http.client import HTTPException, HTTPSConnection

HOST = "minecraft.curseforge.com"
SETTINGS = "Settings > Environments > curseforge of the repository on GitHub"


class NotSent(OSError):
    """The connection was not made, so CurseForge got nothing."""


def connect():
    return HTTPSConnection(HOST, timeout=300)


def credentials():
    """Return the token and the project ID, or stop with what a person has to set. Never show the token."""
    token, project = (os.environ.get(name, "").strip() for name in ("CURSEFORGE_TOKEN", "CURSEFORGE_PROJECT_ID"))
    if not re.fullmatch(r"[!-~]+", token):
        sys.exit(f"::error::The secret CURSEFORGE_TOKEN is missing or has characters that a token cannot have. "
                 f"Create a token at https://authors.curseforge.com/#/settings/api-tokens and put it into {SETTINGS}.")
    if not re.fullmatch(r"[0-9]+", project):
        sys.exit(f"::error::The variable CURSEFORGE_PROJECT_ID is missing or not a number. "
                 f"Put the project ID from the overview of the project on CurseForge into {SETTINGS}.")
    return token, project


def request(token, method, path, body=None, headers=None, connect=connect):
    """Return the status, the text and the Retry-After header of an answer.

    Redirects are not followed, because they would take the token along. Some errors repeat the token, so it is removed.
    """
    connection = connect()
    try:
        connection.connect()
    except OSError as error:
        raise NotSent(f"No connection to CurseForge: {error}") from error
    try:
        connection.request(method, path, body, {"X-Api-Token": token, "User-Agent": "curseforge-upload", **(headers or {})})
        response = connection.getresponse()
        text = response.read().decode(errors="replace").replace(token, "***")
        return response.status, text, response.headers.get("Retry-After")
    finally:
        connection.close()


def get(token, path, connect=connect):
    """Read JSON. Stop if CurseForge does not accept the token."""
    status, text, _ = request(token, "GET", path, connect=connect)
    if status in (400, 401):
        sys.exit(f"::error::CurseForge does not accept the token. Renew CURSEFORGE_TOKEN in {SETTINGS}. {shown(text)}")
    if status != 200:
        raise HTTPException(f"{path}: HTTP {status} {shown(text)}")
    return json.loads(text)


def post_file(token, project, metadata, name, content, connect=connect):
    """Send a jar once."""
    jar = part(f'name="file"; filename="{name}"', "application/java-archive", content)
    return post(token, f"/api/projects/{project}/upload-file", [metadata_part(metadata), jar], connect)


def post_metadata(token, project, metadata, connect=connect):
    """Change a file once. CurseForge keeps what the metadata does not name."""
    return post(token, f"/api/projects/{project}/update-file", [metadata_part(metadata)], connect)


def post(token, path, parts, connect):
    boundary = secrets.token_hex(16)
    body = b"".join(f"--{boundary}\r\n".encode() + part for part in parts) + f"--{boundary}--\r\n".encode()
    headers = {"Content-Type": f"multipart/form-data; boundary={boundary}"}
    return request(token, "POST", path, body, headers, connect)


def metadata_part(metadata):
    return part('name="metadata"', "application/json", json.dumps(metadata).encode())


def part(disposition, content_type, content):
    head = f"Content-Disposition: form-data; {disposition}\r\nContent-Type: {content_type}\r\n\r\n"
    return head.encode() + content + b"\r\n"


def shown(text):
    """Return the start of an answer in one line, which GitHub cannot take for a command."""
    return json.dumps(text[:500])
