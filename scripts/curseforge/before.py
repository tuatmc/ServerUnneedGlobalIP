#!/usr/bin/env python3
"""Print what the earlier attempts of this run did with a jar: stored, not stored or unclear.

With --unclear, stop with an error that names the jars for which it is not clear after this attempt.

Usage: before.py <name of the job>   (in GitHub Actions, with GH_TOKEN)
       before.py --unclear
"""

import os
import sys

from history import NOT_STORED, UNCLEAR, jobs, results_before, shows_attempts
from notice import BY_HAND


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    attempt = int(os.environ["GITHUB_RUN_ATTEMPT"])
    if sys.argv[1] == "--unclear":
        stop_if_unclear(results_before(attempt + 1, uploads(jobs(os.environ["GITHUB_RUN_ID"]))))
    else:
        print(f"result={result_before(sys.argv[1], attempt)}")


def result_before(name, attempt):
    if attempt == 1:
        return NOT_STORED
    run_jobs = jobs(os.environ["GITHUB_RUN_ID"])
    if not shows_attempts(attempt - 1, run_jobs):
        return UNCLEAR
    return results_before(attempt, uploads(run_jobs)).get(name, NOT_STORED)


def uploads(run_jobs):
    return [job for job in run_jobs if job["name"].startswith("Upload ") and job["status"] == "completed"]


def stop_if_unclear(results):
    unclear = [name.removeprefix("Upload ") for name, result in sorted(results.items()) if result == UNCLEAR]
    if unclear:
        sys.exit(f"::error::It is not clear whether CurseForge stored {', '.join(unclear)}. No re-run sends this again. "
                 f"{BY_HAND}")


if __name__ == "__main__":
    main()
