#!/usr/bin/env python3
"""ローダーが対応していて, このリポジトリがまだ対応していないMinecraftを1つ探し, `名前=値` の行で出す. 無ければ何も出さない.

使い方: ./scripts/minecraft/detect.py
"""

import json
import subprocess
import sys

from loaders import find_loader
from mojang import releases
from repository import (
    RUNTIMES,
    build_minecraft,
    is_patchable,
    module_name,
    modules,
    newest_module,
    parse,
    series_module,
    series_of,
)


def main():
    check_sources()
    proposals = find_proposals()
    updates = ((runtime, version) for runtime in RUNTIMES for version in find_updates(runtime))
    for runtime, version in updates:
        if not is_blocked(runtime, version, proposals):
            print(f"runtime={runtime}\nversion={version}")
            break


def check_sources():
    """対応済みのバージョンも見つからなければ, 配布元の形式が変わったとみなして止める."""
    for runtime in RUNTIMES:
        current = build_minecraft(runtime, newest_module(runtime))
        if current not in releases() or find_loader(runtime, current) is None:
            sys.exit(f"配布元の情報を読めない. {runtime}の{current}用が見つからない")


def find_proposals():
    """`minecraft/<ランタイム>/<バージョン>` のブランチのPRを, 閉じたものも含めて返す."""
    command = "gh pr list --state all --limit 1000 --json headRefName,isCrossRepository,state"
    listed = subprocess.run(command.split(), check=True, stdout=subprocess.PIPE).stdout
    branches = [(pr["headRefName"].split("/"), pr["state"]) for pr in json.loads(listed) if not pr["isCrossRepository"]]
    return [(*name[1:], state) for name, state in branches if name[0] == "minecraft" and len(name) == 3]


def find_updates(runtime):
    """モジュールが無い新しい系列と, モジュールがある系列の修正リリースから, ローダーが対応する最新のものを返す."""
    newest = parse(series_of(newest_module(runtime)))
    new_series = [v for v in releases() if parse(series_of(v)) > newest and parse(v) >= parse(module_name(runtime, v))]
    patchable = {series_module(module, runtime) for module in modules(runtime) if is_patchable(module)}
    newest_first = sorted(patchable, key=parse, reverse=True)
    patches = [newer_patches(build_minecraft(runtime, module)) for module in newest_first]
    return filter(None, (newest_supported(runtime, versions) for versions in [new_series, *patches]))


def newer_patches(current):
    """currentと同じ系列の, currentより新しい正式リリースを返す."""
    return [v for v in releases() if series_of(v) == series_of(current) and parse(v) > parse(current)]


def newest_supported(runtime, versions):
    """ローダーが対応する最新のものを返す. 無ければNone."""
    return next((v for v in sorted(versions, key=parse, reverse=True) if find_loader(runtime, v)), None)


def is_blocked(runtime, minecraft, proposals):
    """同じもののPRを出したことがあるか. まだどのモジュールも無い系列では, 共有のコードを直しているPRも待つ."""
    same_series = [proposal for proposal in proposals if series_of(proposal[1]) == series_of(minecraft)]
    if not series_module(minecraft) and any(state == "OPEN" for _, _, state in same_series):
        return True
    own = [version for proposed, version, _ in same_series if proposed == runtime]
    return minecraft in own if series_module(minecraft, runtime) else bool(own)


if __name__ == "__main__":
    main()
