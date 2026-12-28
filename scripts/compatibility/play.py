"""Starts the server and the client, opens the server list and joins through the mod. Runs only in the sandbox.

Prints what is wrong and exits with 1, or prints nothing.

Usage: play.py <game as JSON> <directory for logs and screenshots>
"""

import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path

import network
from screen import Screen
from settings import ICON_COLOR, PLAYER

MULTIPLAYER_BUTTON = (427, 268)  # NeoForge has it a little higher, and this is in both
FIRST_SERVER = (158, 118)
JOIN_BUTTON = (218, 395)
LOGIN = rf"{PLAYER}\[/([\d.]+):\d+\] logged in"
# Forge shortens the package in the log of the server. The loaders warn when they complete a config file
MOD_NAME = r"(serverunneedglobalip(?!-\w+\.toml)|dev\.sugawa|de\.su\.se\.)"
MOD_ERROR = re.compile(rf"([/\t](WARN|ERROR|FATAL)[\]\t]|^(log_raw)?\s+at ).*{MOD_NAME}", re.IGNORECASE)

# Forge for 1.14.4 to 1.20.1 can crash on its own config before it loads any mod
FORGE_CONFIG_CRASH = "FMLConfig.loadFrom("
# Forge 26.0.52 to 27.0.47 crashes on a click before this, also without the mod
GAME_LOADED = "Sound engine started"


class Program:
    """A game that writes a log."""

    def __init__(self, command, directory, log: Path, **environment):
        self._command, self._directory, self._log = command, directory, log
        self._environment = {**os.environ, **environment}
        self._start()

    def _start(self):
        self._process = subprocess.Popen(self._command, cwd=self._directory, env=self._environment,
                                         stdin=subprocess.PIPE, stdout=self._log.open("wb"), stderr=subprocess.STDOUT)

    def becomes_ready(self, is_ready):
        """Wait until the game is ready. Start it once more if Forge crashed on its own config."""
        result = wait(is_ready, 240, self)
        if result or self.is_running() or FORGE_CONFIG_CRASH not in self.text():
            return result
        self._start_again()
        return wait(is_ready, 240, self)

    def _start_again(self):
        crash = self._log.rename(self._log.with_suffix(".crash.log"))
        print(f"Forge crashed on its own config, starting again: {crash.name}", file=sys.stderr, flush=True)
        self._start()

    def text(self):
        return self._log.read_text(errors="replace")

    def is_running(self):
        return self._process.poll() is None

    def finds(self, pattern, seconds):
        """Wait until the log contains the pattern."""
        return wait(lambda: self.has(pattern), seconds, self)

    def has(self, pattern):
        return re.search(pattern, self.text())

    def stop(self):
        """Give it a moment only. Minecraft can wait long for the disk, also without the mod."""
        try:
            self._process.communicate(b"stop\n", timeout=10)
        except subprocess.TimeoutExpired:
            self._process.kill()


def wait(condition, seconds, program):
    """Return the result of the condition, or None if it stays false or the program ends."""
    end = time.monotonic() + seconds
    while time.monotonic() < end and program.is_running():
        if result := condition():
            return result
        time.sleep(0.5)
    return condition() or None


class Play:
    """One check of a game."""

    def __init__(self, game, results: Path):
        self.game, self.results = game, results
        self.network = network.Network(Path(game["network"]), self._log)
        self.shim = {"LD_PRELOAD": f"{game['network']}/udpshim.so"}
        self.server = self.client = self.screen = None

    def _log(self, message):
        with (self.results / "network.log").open("a") as log:
            log.write(f"{time.strftime('%H:%M:%S')} {message}\n")

    def problems(self):
        problems = []
        for step in (self.start_server, self.open_server_list, self.show_status, self.join, self.stay):
            if problem := step():
                problems.append(problem)
                # Joining also works without the status
                if step != self.show_status:
                    break
        if self.screen:
            self.screen.save(self.results / "end.png")
        if self.server.is_running():
            self.server.stop()
        return problems + self._mod_errors()

    def start_server(self):
        self.network.start()
        log = self.results / "server.log"
        self.server = Program(self.game["server_command"], self.game["server"], log, **self.shim)
        if not self.server.becomes_ready(lambda: self.server.has(r"Done \(")):
            return "The server did not start"
        if not self.server.finds(r"\[ServerUnneedGlobalIP\] Ready\b", 30):
            return "The mod did not become ready on the server"

    def open_server_list(self):
        self.screen = Screen(Path("/tmp"))
        options = network.java_options(self.game["network"], self.game["libraries"])
        self.client = Program(
            [*self.game["client_command"], "--username", PLAYER], self.game["client"], self.results / "client.log",
            **self.shim, JAVA_TOOL_OPTIONS=options, DISPLAY=Screen.NAME,
            LIBGL_ALWAYS_SOFTWARE="1", ALSOFT_DRIVERS="null",
            SDL_VIDEO_FORCE_EGL="1")  # Minecraft 26.4 finds no graphics otherwise
        if not self.client.becomes_ready(self._ask_for_status):
            return "The client did not start, or the mod did not ask for the status over https"

    def _ask_for_status(self):
        if not self.client.has(GAME_LOADED):
            return False
        self.screen.click(*MULTIPLAYER_BUTTON)
        return self.network.requested.wait(2)

    def show_status(self):
        if not self.network.answered.wait(20):
            return "The mod did not answer with the status of the server"
        is_shown = wait(self._status_place, 20, self.client)
        self.screen.save(self.results / "list.png")
        if not is_shown:
            return "The server list does not show the status that came over https"

    def _status_place(self):
        """The icon of the server is a part of the status."""
        return self.screen.find(ICON_COLOR)

    def join(self):
        x, y = self._status_place() or FIRST_SERVER
        self.screen.click(x + 150, y)
        self.screen.click(*JOIN_BUTTON)
        login = self.server.finds(LOGIN, 60)
        if not login:
            return "The client did not join through the mod"
        if login[1] != network.CLIENT_ADDRESS:
            return f"The server sees the player at {login[1]} instead of {network.CLIENT_ADDRESS}"

    def stay(self):
        """Give the world time to load, all of it through the mod."""
        if self.server.finds(rf"{PLAYER} (lost connection|left the game)", 5) or not self.client.is_running():
            return "The player did not stay on the server"

    def _mod_errors(self):
        programs = {"server": self.server, "client": self.client}
        return [f"In the log of the {name}: {line[:300]}" for name, program in programs.items() if program
                for line in self._error_lines(program)[:5]]

    def _error_lines(self, program):
        """Remove the directory of the check, because its path can contain the name of the mod.

        Minecraft 1.12 prints the class path, because it finds no narrator on Linux.
        """
        lines = program.text().replace(str(self.results.parents[1]), "").splitlines()
        return [line for line in lines if MOD_ERROR.search(line) and "NarratorLinux" not in line]


def main():
    problems = Play(json.loads(sys.argv[1]), Path(sys.argv[2])).problems()
    print("\n".join(problems))
    sys.exit(bool(problems))


if __name__ == "__main__":
    main()
