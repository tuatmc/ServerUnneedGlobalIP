#!/usr/bin/env bash
# Open a draft PR to main from a minecraft/<runtime>/<version> branch and print what CI needs as `name=value` lines.
# Usage: propose.sh Fabric 26.5
set -euo pipefail

runtime=$1
version=$2
branch=minecraft/$runtime/$version
title="Support Minecraft $version on $runtime"
repository=$GITHUB_SERVER_URL/$GITHUB_REPOSITORY

cd "$(dirname "$0")/../.."
description=$(./scripts/minecraft/update.py "$runtime" "$version")
{
    git switch -c "$branch"
    git add -A
    git commit -m "$title"
    modules=$(./scripts/minecraft/changed.py HEAD^ HEAD)
    git push origin "$branch"
} >&2

# A leftover branch would make the next run fail to push
url=$(gh pr create --draft --base main --head "$branch" --title "$title" --body "$description

After the merge, add Minecraft $version by hand to the file of that jar on CurseForge.

This is merged into \`main\` automatically when [CI]($repository/actions/runs/$GITHUB_RUN_ID) succeeds.

If this pull request is still open after CI has finished, CI failed. If the jar fails in the game or its code does not compile, an issue says what to do. For anything else there is no issue, so look at the failed job: if a download failed, press \"Re-run failed jobs\". Otherwise, fix the cause on this branch, such as a Gradle plugin that is too old for Minecraft $version.") ||
    { git push origin --delete "$branch" >&2; exit 1; }

echo "modules=$modules"
echo "commit=$(git rev-parse HEAD)"
echo "pull-request=$url"
