"""Messages for the person who looks at a run in GitHub Actions."""

import os
import sys

BY_HAND = ("If a jar is missing in the Files tab of the project on CurseForge, run Release by hand on main with its "
           "module in the field jars, such as Forge:1.20.")


def warn(text):
    """Show a warning in the log and in the summary of the run."""
    print(f"::warning::{text}", file=sys.stderr, flush=True)
    if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(summary, "a", encoding="utf-8") as file:
            file.write(f"> [!WARNING]\n> {text}\n\n")
