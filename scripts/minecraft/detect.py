#!/usr/bin/env python3
"""モジュールが無い新しいMinecraftの系列を探し, 結果を `名前=値` の行で出す.

state: none (新しいバージョンは無い), waiting (ローダーを待つ), overdue (長く揃わない), ready (揃った)
"""

import sys
from datetime import datetime, timedelta, timezone

from loaders import missing_loaders
from mojang import release_dates
from repository import is_newer_series, newest_module, parse, series_of

WAITING_LIMIT = timedelta(days=14)


def detect(current, releases, now):
    """最新の系列の状態を返す."""
    candidates = newest_series(current, releases)
    if not candidates:
        return {"state": "none"}
    result = {"series": series_of(candidates[0])}
    for version in candidates:
        if not missing_loaders(version):
            return result | {"state": "ready", "version": version}
    waited = now - releases[candidates[-1]]
    state = "overdue" if waited >= WAITING_LIMIT else "waiting"
    return result | {"state": state, "missing": ", ".join(missing_loaders(candidates[0]))}


def newest_series(current, releases):
    """currentより新しい系列のうち, 最新の系列の正式リリースを新しい順に返す.

    ローダーの正式リリースは系列の最後の修正リリースにだけ出ることがあるので, 新しい修正リリースを優先する.
    """
    newer = [version for version in releases if is_newer_series(version, current)]
    newer.sort(key=parse, reverse=True)
    return [version for version in newer if series_of(version) == series_of(newer[0])]


def check_sources(current, releases):
    """対応済みのバージョンも見つからなければ, 配布元の形式が変わったとみなして止める."""
    missing = missing_loaders(current) + ([] if current in releases else ["Minecraft"])
    if missing:
        sys.exit(f"配布元の情報を読めない. {current}用が見つからない: {', '.join(missing)}")


def main():
    current = newest_module()
    releases = release_dates()
    check_sources(current, releases)
    for name, value in detect(current, releases, datetime.now(timezone.utc)).items():
        print(f"{name}={value}")


if __name__ == "__main__":
    main()
