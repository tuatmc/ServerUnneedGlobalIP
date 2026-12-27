#!/usr/bin/env python3
"""Turn the output of plan.py on standard input into a Markdown table.

Usage: table.py < uploads.json
"""

import json
import sys

COLUMNS = {
    "jar": "Jar",
    "minecraft": "Minecraft",
    "loaders": "Loader",
    "environments": "Environment",
    "dependencies": "Required dependency",
    "releaseType": "Release type",
    "changelog": "Changelog",
}


def main():
    uploads = json.load(sys.stdin)
    print(f"### Uploads to CurseForge: {len(uploads)}\n")
    if uploads:
        rows = [COLUMNS.values(), ["---"] * len(COLUMNS), *([upload[key] for key in COLUMNS] for upload in uploads)]
        print("\n".join(row(cells) for cells in rows))


def row(cells):
    texts = (cell if isinstance(cell, str) else ", ".join(cell) for cell in cells)
    return f"| {' | '.join(text.replace('|', r'\|') for text in texts)} |"


if __name__ == "__main__":
    main()
