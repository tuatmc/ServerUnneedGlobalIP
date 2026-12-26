"""A screen without a monitor: runs Xvfb, clicks, and reads what is shown."""

import ctypes
import struct
import subprocess
import time
import zlib
from pathlib import Path

WIDTH, HEIGHT = 854, 480


class Screen:
    """The only display of the sandbox."""

    NAME = ":1"

    def __init__(self, directory: Path):
        """The directory gets the content of the screen as a file."""
        self._frame = directory / "Xvfb_screen0"
        size = f"{WIDTH}x{HEIGHT}x24"
        command = ["Xvfb", self.NAME, "-screen", "0", size, "-fbdir", directory]
        _wait_until_ready(subprocess.Popen(command, stderr=subprocess.DEVNULL))
        self._x11, self._xtst = ctypes.CDLL("libX11.so.6"), ctypes.CDLL("libXtst.so.6")
        self._x11.XOpenDisplay.restype = ctypes.c_void_p
        self._display = ctypes.c_void_p(self._x11.XOpenDisplay(self.NAME.encode()))

    def click(self, x, y):
        """Move first, because the game misses a click on the place where the pointer already is."""
        for distance in (9, 0):
            self._xtst.XTestFakeMotionEvent(self._display, -1, x + distance, y, 0)
            self._flush(0.2)
        for is_down in (1, 0):
            self._xtst.XTestFakeButtonEvent(self._display, 1, is_down, 0)
            self._flush(0.05)

    def _flush(self, pause):
        self._x11.XFlush(self._display)
        time.sleep(pause)

    def rows(self):
        """Return the rows of the screen as RGB, from the XWD format."""
        content = self._frame.read_bytes()
        header = struct.unpack_from("!25I", content)
        start, stride = header[0] + header[19] * 12, header[12]
        return [_to_rgb(content[start + y * stride :][: WIDTH * 4]) for y in range(HEIGHT)]

    def find(self, color):
        """Return the middle of what is shown in a color, or None."""
        found = [(x, y) for y, row in enumerate(self.rows())
                 for x in range(WIDTH) if row[x * 3 : x * 3 + 3] == color]
        return tuple(sum(values) // len(found) for values in zip(*found)) if len(found) > 1000 else None

    def save(self, file: Path):
        file.write_bytes(png(self.rows()))


def _wait_until_ready(xvfb):
    end = time.monotonic() + 20
    while not Path("/tmp/.X11-unix/X1").exists():
        if xvfb.poll() is not None or time.monotonic() > end:
            raise RuntimeError(f"Xvfb did not start. Exit code: {xvfb.poll()}")
        time.sleep(0.1)


def _to_rgb(row):
    result = bytearray(WIDTH * 3)
    for channel in range(3):
        result[channel::3] = row[2 - channel :: 4]
    return bytes(result)


def png(rows):
    """Return RGB rows as a PNG file."""
    size = struct.pack("!2I5B", len(rows[0]) // 3, len(rows), 8, 2, 0, 0, 0)
    content = zlib.compress(b"".join(b"\0" + row for row in rows))
    return b"\x89PNG\r\n\x1a\n" + _chunk(b"IHDR", size) + _chunk(b"IDAT", content) + _chunk(b"IEND", b"")


def _chunk(kind, data):
    return struct.pack("!I", len(data)) + kind + data + struct.pack("!I", zlib.crc32(kind + data))
