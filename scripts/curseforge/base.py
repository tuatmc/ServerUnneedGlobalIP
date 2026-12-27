#!/usr/bin/env python3
"""Print the commit that this run of the release workflow compares the versions with.

Usage: base.py   (in GitHub Actions, with GH_TOKEN)
"""

import os
import sys

from history import base_commit, jobs, runs


def main():
    own = {"id": int(os.environ["GITHUB_RUN_ID"]), "run_number": int(os.environ["GITHUB_RUN_NUMBER"]),
           "head_sha": os.environ["GITHUB_SHA"]}
    base = base_commit(own, list(runs()), jobs)
    print(f"::notice::Compared the versions with {base}", file=sys.stderr)
    print(base)


if __name__ == "__main__":
    main()
