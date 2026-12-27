#!/usr/bin/env python3
"""Report the jars that failed in the game, with one open issue for each jar.

New failures of a jar with an open issue become a comment. A failure that any issue of the jar names, open or closed, is
not reported again. RUN is the URL to show.

Usage: report_failures.py <directory with a report.md for each failure>
"""

import json
import os
import subprocess
import sys
from itertools import groupby
from pathlib import Path


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    reports = [file.read_text(encoding="utf-8") for file in Path(sys.argv[1]).rglob("report.md")]
    fields = "number,state,title,body,comments"
    issues = json.loads(gh("issue", "list", "--state", "all", "--limit", "1000", "--json", fields))
    for arguments, text in actions(reports, issues, os.environ["RUN"]):
        print(gh(*arguments, "--body-file", "-", text=text), end="")


def gh(*arguments, text=None):
    return subprocess.run(["gh", *arguments], check=True, input=text, stdout=subprocess.PIPE, encoding="utf-8").stdout


def actions(reports, issues, run):
    """Return the arguments for gh and the text of each issue or comment to write."""
    result = []
    for jar, found in groupby(sorted(reports), key=jar_of):
        about = [issue for issue in issues if jar_of(issue["title"]) == jar]
        if new := unknown(found, about):
            result.append((destination(about, new), describe(new, run)))
    return result


def jar_of(text):
    """Return the start of the title, which names the jar. Other issues do not have it."""
    jar, separator, _ = text.partition(" failed the check with ")
    return jar if separator else None


def unknown(reports, issues):
    """Return the reports whose title is not a line of an issue or of its comments."""
    texts = [text for issue in issues
             for text in (issue["title"], issue["body"], *(comment["body"] for comment in issue["comments"]))]
    known = {line for text in texts for line in text.splitlines()}
    return [report for report in reports if title(report) not in known]


def title(report):
    return report.splitlines()[0]


def destination(issues, reports):
    number = next((issue["number"] for issue in issues if issue["state"] == "OPEN"), None)
    return ("issue", "comment", str(number)) if number else ("issue", "create", "--title", title(reports[0]))


def describe(reports, run):
    """Name every failure on a line of its own, and show the first report."""
    titles = "\n".join(map(title, reports))
    details = reports[0].partition("\n")[2].strip()
    return f"Run: {run}\n\n{titles}\n\nThe first one:\n\n{details}\n"


if __name__ == "__main__":
    main()
