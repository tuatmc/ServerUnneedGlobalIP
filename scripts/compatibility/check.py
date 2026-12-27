#!/usr/bin/env python3
"""Check a jar in the real game: a client opens the server list and joins a server through the mod.

Downloads the games first. Then plays in a sandbox without a network, so the mod never contacts anything outside.
Everything is stored in build/compatibility, with the logs and screenshots of each game in results.

A Minecraft version inside the range is checked with its newest loader. The newest checked one is refused, use newest.

Exits with 1 if the jar failed, and with 75 if the games could not be downloaded.

Usage: check.py <jar> <Runtime:version> <oldest|newest|Minecraft version>...
"""

import dataclasses
import json
import shutil
import subprocess
import sys
import time
from pathlib import Path

import settings
from install import Installer
from targets import is_between, newest_target, passed_line, targets

from download import DOWNLOAD_ERRORS, retried
from modules import ROOT, RUNTIMES, Module

HOME = ROOT / "build/compatibility"
ENDS = ("oldest", "newest")
DOWNLOAD_FAILED = 75


def main():
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    jar, (runtime, _, minecraft), versions = Path(sys.argv[1]), sys.argv[2].partition(":"), sys.argv[3:]
    module = Module(runtime, minecraft)
    if runtime not in RUNTIMES or not module.declaration.exists() or not jar.is_file():
        sys.exit(__doc__)
    if not all(version in ENDS or is_between(module, version) for version in versions):
        sys.exit(__doc__)
    codes = {code for version in versions for code in check_version(module, version, jar)}
    sys.exit(1 if 1 in codes else max(codes))


def check_version(module, version, jar):
    """Return the exit codes for the targets of one end of the ranges or of one Minecraft."""
    if version in ENDS:
        return [check(target, jar) for target in targets(module, version)]
    try:
        target = newest_target(module, version)
        if target is None:
            raise OSError("no loader supports it")
    except DOWNLOAD_ERRORS as error:
        print(f"{module.runtime} {version}: found no loader: {error}", flush=True)
        return [DOWNLOAD_FAILED]
    return [check(target, jar)]


def check(target, jar):
    """Return the exit code for a target."""
    print(f"{target}: installing", flush=True)
    try:
        game = retried(Installer(HOME).install, target)
    except DOWNLOAD_ERRORS as error:
        print(f"{target}: could not install the game: {error}", flush=True)
        return DOWNLOAD_FAILED
    settings.write(game, jar)
    start = time.monotonic()
    results = _new_directory(HOME / "results" / str(target))
    problems = _play(game, results)
    print(f"{target}: {'failed' if problems else 'passed'} after {time.monotonic() - start:.0f} s", flush=True)
    if problems:
        print(problems, flush=True)
        _write_report(target, jar, problems)
        return 1
    (results / "passed").write_text(f"{passed_line(jar.name, target)}\n")
    return 0


def _new_directory(directory):
    shutil.rmtree(directory, ignore_errors=True)
    directory.mkdir(parents=True)
    return directory


def _play(game, results):
    """Return the problems. Only the home of the check can be written, and only 127.0.0.1 can be reached."""
    scripts = Path(__file__).resolve().parent
    description = json.dumps(dataclasses.asdict(game), default=str)
    result = subprocess.run(
        ["bwrap", "--unshare-net", "--unshare-pid", "--die-with-parent",
         "--ro-bind", "/", "/", "--dev", "/dev", "--proc", "/proc", "--tmpfs", "/tmp",
         "--ro-bind", ROOT, ROOT, "--bind", HOME, HOME, "--ro-bind", game.network / "hosts", "/etc/hosts",
         "--setenv", "HOME", "/tmp",
         sys.executable, scripts / "play.py", description, results],
        stdin=subprocess.DEVNULL, stdout=subprocess.PIPE, text=True)
    return result.stdout.strip() or ("The check itself failed, see the log of the job" if result.returncode else "")


def _write_report(target, jar, problems):
    """Write the title and the text of an issue."""
    results = HOME / "results" / str(target)
    fabric_api = f" and Fabric API {target.fabric_api}" if target.fabric_api else ""
    loader = f"{target.runtime} {target.loader}{fabric_api}"
    title = f"`{jar.name}` failed the check with {loader} on Minecraft {target.minecraft}"
    ends = [f"End of {log.name}:\n{_code_block(_end(log))}" for log in sorted(results.glob("*.log"))]
    (results / "report.md").write_text("\n\n".join([title, _code_block(problems), *ends]) + "\n")


def _code_block(text):
    """The fence is longer than any that a log contains."""
    fence = "`" * 20
    return f"{fence}\n{text}\n{fence}"


def _end(log):
    return "\n".join(line[:300] for line in log.read_text(errors="replace").splitlines()[-40:])


if __name__ == "__main__":
    main()
