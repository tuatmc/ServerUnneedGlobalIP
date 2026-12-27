#!/usr/bin/env python3
"""Raise one number of the mod versions and reset the lower ones.

Usage: raise.py <a|b|c> <java8|java21|runtime:version>...
Examples: raise.py c java21       (every jar of core/java21, after a fix in it)
          raise.py b Forge:1.20.6 (one jar)
"""

import sys

from modules import modules, parse


def main():
    part, *targets = sys.argv[1:] or [None]
    if part not in ("a", "b", "c") or not targets:
        sys.exit(__doc__)
    for module in find(set(targets)):
        old = module.properties["version"]
        new = raised(old, "abc".index(part))
        module.write(version=new)
        print(f"{module.directory}: {old} -> {new}")


def raised(version, index):
    """Raise one number of a version and set the lower ones to 0."""
    numbers = parse(version)
    return ".".join(map(str, [*numbers[:index], numbers[index] + 1, *[0] * (len(numbers) - index - 1)]))


def find(targets):
    """Return the modules that a target names, by their core or by themselves."""
    names = {module: {module.properties["core"], f"{module.runtime}:{module.name}"} for module in modules()}
    unknown = targets - set().union(*names.values())
    if unknown:
        sys.exit(f"Unknown: {', '.join(sorted(unknown))}")
    return [module for module, own in names.items() if own & targets]


if __name__ == "__main__":
    main()
