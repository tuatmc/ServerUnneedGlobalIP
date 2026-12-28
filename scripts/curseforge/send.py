#!/usr/bin/env python3
"""Upload one jar to CurseForge and print whether it was stored, and its file ID.

Exits with an error if that is not clear. Tries again only if CurseForge surely did not store the jar.

Usage: send.py <jar>   (with CURSEFORGE_TOKEN, CURSEFORGE_PROJECT_ID and METADATA)
"""

import json
import os
import sys
import time
from http.client import HTTPException
from pathlib import Path

import api
from history import NOT_STORED, STORED, UNCLEAR

BUSY = "busy"
LONGEST_PAUSE = 120


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    jar = Path(sys.argv[1])
    token, project = api.credentials()
    arguments = token, project, json.loads(os.environ["METADATA"]), jar.name, jar.read_bytes()
    result, message, file = send_for_id(lambda: api.post_file(*arguments))
    print(message, file=sys.stderr)
    if result == UNCLEAR:
        sys.exit("::error::It is not clear whether CurseForge stored the jar. Look at the Files tab of the project "
                 "before doing anything else.")
    print(f"result={result}")
    if result == STORED:
        print(f"file={file}")


def send_for_id(post):
    """Return the result, what CurseForge answered, and the file ID if the result is stored."""
    answers = []

    def kept_post():
        answers.append(post())
        return answers[-1]
    result, message = send(kept_post)
    return result, message, json.loads(answers[-1][1])["id"] if result == STORED else None


def send(post, tries=5, sleep=time.sleep):
    """Return the result and what CurseForge answered."""
    for remaining in reversed(range(tries)):
        result, message, pause = attempt(post)
        if result != BUSY:
            return result, message
        if remaining:
            print(f"Trying again in {pause} s: {message}", file=sys.stderr, flush=True)
            sleep(pause)
    return NOT_STORED, message


def attempt(post):
    try:
        status, text, retry_after = post()
    except api.NotSent as error:
        return BUSY, str(error), 30
    except (OSError, HTTPException) as error:
        return UNCLEAR, f"No answer: {error!r}", None
    return judge(status, text), f"HTTP {status} {api.shown(text)}", pause(retry_after)


def judge(status, text):
    """An answer in 4xx refuses the request. After anything else without a file ID, the jar can be there."""
    if status == 429:
        return BUSY
    if 400 <= status < 500 and status != 408:
        return NOT_STORED
    return STORED if 200 <= status < 300 and has_file_id(text) else UNCLEAR


def has_file_id(text):
    try:
        return isinstance(json.loads(text)["id"], int)
    except (ValueError, KeyError, TypeError):
        return False


def pause(retry_after):
    return min(int(retry_after), LONGEST_PAUSE) if (retry_after or "").isdecimal() else 30


if __name__ == "__main__":
    main()
