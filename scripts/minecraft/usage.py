"""The tables of docs/*/usage.md that tell players which jar they need."""

import re

from modules import ROOT, parse, substitute

LANGUAGES = ("en", "ja")


def show_widened(module, minecraft):
    """Change the Minecraft versions in the row of the jar, such as 26.4.x to 26.4 – 26.5.x."""
    jar = rf"`serverunneedglobalip-{re.escape(module.name)}-<[^>]+>-{module.runtime.lower()}\.jar`"
    year, drop, *_ = parse(minecraft)
    for language in LANGUAGES:
        file = ROOT / f"docs/{language}/usage.md"
        substitute(file, rf"^\| [^|\n]+ \|(?=.*\| {jar} \|$)", f"| {module.name} – {year}.{drop}.x |")
