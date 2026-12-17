#!/usr/bin/env python3
"""新しいMinecraftの系列と, モジュールがある系列の修正リリースを探し, 結果を `名前=値` の行で出す.

使い方: ./scripts/minecraft/detect.py [PRを出したことがあるバージョン...]

versions: PRを出すバージョン (JSON)
state: 新しい系列の状態. none (無い), proposed (PRを出した), waiting (ローダーを待つ), overdue (長く揃わない), ready (揃った)
"""

import json
import sys
from datetime import datetime, timedelta, timezone

from loaders import missing_loaders
from mojang import release_dates
from repository import build_minecraft, is_newer_series, newest_module, parse, series_of, upgradable_modules

WAITING_LIMIT = timedelta(days=14)


def detect_series(current, releases, proposed, now):
    """モジュールが無い最新の系列の状態を返す."""
    candidates = newest_series(current, releases)
    if not candidates:
        return {"state": "none"}
    result = {"series": series_of(candidates[0])}
    if result["series"] in map(series_of, proposed):
        return result | {"state": "proposed"}
    if version := newest_supported(candidates):
        return result | {"state": "ready", "version": version}
    waited = now - releases[candidates[-1]]
    state = "overdue" if waited >= WAITING_LIMIT else "waiting"
    return result | {"state": state, "missing": ", ".join(missing_loaders(candidates[0]))}


def newest_series(current, releases):
    """currentより新しい系列のうち, 最新の系列の正式リリースを新しい順に返す."""
    newer = sorted((v for v in releases if is_newer_series(v, current)), key=parse, reverse=True)
    return [version for version in newer if series_of(version) == series_of(newer[0])]


def detect_patches(releases, proposed):
    """モジュールがある系列ごとに, ローダーが揃った最新の修正リリースを返す."""
    builds = map(build_minecraft, upgradable_modules().values())
    supported = [newest_supported(newer_patches(build, releases)) for build in builds]
    return [version for version in supported if version and version not in proposed]


def newer_patches(current, releases):
    """currentと同じ系列の, currentより新しい正式リリースを新しい順に返す."""
    same_series = [version for version in releases if series_of(version) == series_of(current)]
    return sorted((v for v in same_series if parse(v) > parse(current)), key=parse, reverse=True)


def newest_supported(candidates):
    """新しい順に並んだバージョンから, 全てのローダーが対応する最初のものを返す. 無ければNone.

    ローダーの正式リリースは系列の最後の修正リリースにだけ出ることがあるので, 新しい修正リリースを優先する.
    """
    return next((version for version in candidates if not missing_loaders(version)), None)


def check_sources(current, releases):
    """対応済みのバージョンも見つからなければ, 配布元の形式が変わったとみなして止める."""
    missing = missing_loaders(current) + ([] if current in releases else ["Minecraft"])
    if missing:
        sys.exit(f"配布元の情報を読めない. {current}用が見つからない: {', '.join(missing)}")


def main():
    proposed = sys.argv[1:]
    current = newest_module()
    releases = release_dates()
    check_sources(current, releases)
    series = detect_series(current, releases, proposed, datetime.now(timezone.utc))
    versions = [series["version"]] if series["state"] == "ready" else []
    print(f"versions={json.dumps(versions + detect_patches(releases, proposed))}")
    for name, value in series.items():
        print(f"{name}={value}")


if __name__ == "__main__":
    main()
