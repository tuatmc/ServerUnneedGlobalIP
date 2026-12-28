#!/usr/bin/env python3
"""Print the modules whose jar has not passed with the newest loader of each Minecraft inside its range.

Prints a JSON list for build.yml, with the Minecraft versions to check. Leaves out those that CI checks at the ends.

Usage: unchecked.py <file with the lines of the passed checks>
"""

import sys
from pathlib import Path

from targets import between, newest_target, passed_line

from changed import job, print_matrix
from detect import check_sources
from download import retried
from modules import modules


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    passed = set(Path(sys.argv[1]).read_text().splitlines())
    retried(check_sources)
    due = ((module, unchecked(module, passed)) for module in modules())
    print_matrix(job(module, versions=" ".join(versions)) for module, versions in due if versions)


def unchecked(module, passed):
    """Return the Minecraft versions whose newest loader is not among the passed checks of this jar."""
    newest = (newest_target(module, minecraft) for minecraft in between(module))
    return [target.minecraft for target in newest if target and passed_line(module.jar_name, target) not in passed]


if __name__ == "__main__":
    main()
