#!/usr/bin/env python3
"""Check a jar in the real game: a client opens the server list and joins a server through the mod.

Downloads the games first. Then plays in a sandbox without a network, so the mod never contacts anything outside.
Everything is stored in build/compatibility, with the logs and screenshots of each game in results.

Exits with 1 if the jar failed, and with 75 if the games could not be downloaded.

Usage: check.py <jar> <Runtime:version> <oldest|newest>
"""

import dataclasses
import http.client
import json
import shutil
import subprocess
import sys
import time
from pathlib import Path

import settings
from install import Installer
from targets import targets

from modules import ROOT, RUNTIMES, Module

HOME = ROOT / "build/compatibility"
DOWNLOAD_FAILED = 75
DOWNLOAD_ERRORS = (OSError, http.client.HTTPException, subprocess.SubprocessError)


def main():
    if len(sys.argv) != 4 or sys.argv[3] not in ("oldest", "newest"):
        sys.exit(__doc__)
    jar, (runtime, _, minecraft), end = Path(sys.argv[1]), sys.argv[2].partition(":"), sys.argv[3]
    module = Module(runtime, minecraft)
    if runtime not in RUNTIMES or not module.declaration.exists() or not jar.is_file():
        sys.exit(__doc__)
    codes = {check(target, jar) for target in targets(module, end)}
    sys.exit(1 if 1 in codes else max(codes))


def check(target, jar):
    """Return the exit code for a target."""
    print(f"{target}: installing", flush=True)
    try:
        game = _install(target)
    except DOWNLOAD_ERRORS as error:
        print(f"{target}: could not install the game: {error}", flush=True)
        return DOWNLOAD_FAILED
    settings.write(game, jar)
    start = time.monotonic()
    problems = _play(game, _new_directory(HOME / "results" / str(target)))
    print(f"{target}: {'failed' if problems else 'passed'} after {time.monotonic() - start:.0f} s", flush=True)
    if problems:
        print(problems, flush=True)
        _write_report(target, jar, problems)
    return 1 if problems else 0


def _install(target, tries=3):
    for remaining in reversed(range(tries)):
        try:
            return Installer(HOME).install(target)
        except DOWNLOAD_ERRORS as error:
            if not remaining:
                raise
            print(f"{target}: trying again after an error: {error}", flush=True)
            time.sleep(20)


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
