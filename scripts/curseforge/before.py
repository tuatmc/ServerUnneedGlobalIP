#!/usr/bin/env python3
"""Print what the earlier attempts of this run did with a jar: stored, not stored or unclear.

With --unclear, stop with an error that names the jars for which it is not clear after this attempt.

Usage: before.py <jar>   (in GitHub Actions, with GH_TOKEN)
       before.py --unclear
"""

import os
import sys

from history import NOT_STORED, UNCLEAR, jobs, uploads_until
from notice import BY_HAND


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    run, attempt = os.environ["GITHUB_RUN_ID"], int(os.environ["GITHUB_RUN_ATTEMPT"])
    if sys.argv[1] == "--unclear":
        stop_if_unclear(uploads_until(attempt, jobs(run)))
    else:
        print(f"result={uploads_until(attempt - 1, jobs(run))[sys.argv[1]] if attempt > 1 else NOT_STORED}")


def stop_if_unclear(uploads):
    unclear = [jar for jar, result in sorted(uploads.items()) if result == UNCLEAR]
    if unclear:
        sys.exit(f"::error::It is not clear whether CurseForge stored {', '.join(unclear)}. No re-run sends this again. "
                 f"{BY_HAND}")


if __name__ == "__main__":
    main()
