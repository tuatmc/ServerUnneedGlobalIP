#!/usr/bin/env python3
"""Print whether an earlier attempt of this run stored the jar of a job on CurseForge. Stop if that is not clear.

Usage: before.py <name of the job>   (in GitHub Actions, with GH_TOKEN)
"""

import os
import sys

from history import NOT_STORED, UNCLEAR, jobs, result_before


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    attempt = int(os.environ["GITHUB_RUN_ATTEMPT"])
    result = NOT_STORED if attempt == 1 else result_before(sys.argv[1], attempt, jobs(os.environ["GITHUB_RUN_ID"]))
    if result == UNCLEAR:
        sys.exit("::error::It is not clear whether an earlier attempt stored this jar, so it is not sent again. Look at "
                 "the Files tab of the project on CurseForge. If the jar is not there, run Release by hand for it.")
    print(f"result={result}")


if __name__ == "__main__":
    main()
