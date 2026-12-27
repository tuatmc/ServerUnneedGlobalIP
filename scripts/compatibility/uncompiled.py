#!/usr/bin/env python3
"""Write the report of a jar whose code does not compile with the newest versions. Keeps a report from the game.

Usage: uncompiled.py <jar> <Runtime:version>
"""

import sys
from pathlib import Path

from check import HOME, write_report
from targets import targets

from modules import Module

PROBLEM = "The code does not compile with these versions, see the log of the job"


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    runtime, _, minecraft = sys.argv[2].partition(":")
    target = targets(Module(runtime, minecraft), "newest")[0]
    results = HOME / "results" / str(target)
    results.mkdir(parents=True, exist_ok=True)
    if not (results / "report.md").exists():
        write_report(target, Path(sys.argv[1]), PROBLEM)


if __name__ == "__main__":
    main()
