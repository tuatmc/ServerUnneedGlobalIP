#!/usr/bin/env python3
"""Raise one number of the mod versions, reset the lower ones, and write the changelog that players see on CurseForge.

Usage: raise.py <a|b|c> <java8|java21|runtime:version>... <changelog>
Examples: raise.py c java21 "Fix the reconnect."  (every jar of core/java21, after a fix in it)
          raise.py b Forge:1.20.6 "Add a button." (one jar)
"""

import sys

from modules import named, parse


def main():
    part, *targets, changelog = sys.argv[1:] if len(sys.argv) > 3 else [None, None]
    if part not in ("a", "b", "c") or not is_sentence(changelog):
        sys.exit(__doc__)
    for module in named(targets):
        old = module.properties["version"]
        new = raised(old, "abc".index(part))
        module.write(version=new, changelog=changelog)
        print(f"{module.directory}: {old} -> {new}")


def is_sentence(text):
    """Is it one line with several words? A single word is probably a target, and the changelog was forgotten."""
    return len(text.split()) > 1 and len(text.splitlines()) == 1


def raised(version, index):
    """Raise one number of a version and set the lower ones to 0."""
    numbers = parse(version)
    return ".".join(map(str, [*numbers[:index], numbers[index] + 1, *[0] * (len(numbers) - index - 1)]))


if __name__ == "__main__":
    main()
