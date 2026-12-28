"""What earlier runs of the release workflow did, read from GitHub. What GitHub does not know counts as uploaded."""

import json
import os
import subprocess
import sys
from collections import defaultdict
from itertools import count
from pathlib import Path

sys.path.append(str(Path(__file__).resolve().parents[1] / "minecraft"))
from download import retried
from notice import BY_HAND

# These names are in release.yml, too
PLAN_JOB = "Plan the uploads"
UPLOAD = "Upload "
SEND_STEP = "Send the jar"
REFUSED_STEP = "Fail if CurseForge refused the jar"

# A run that planned its uploads is the only one that does them
PLANNED = "planned"
NOT_PLANNED = "ended without a plan"
UNFINISHED = "not finished"
UNKNOWN = "unknown"

STORED = "stored"
NOT_STORED = "not stored"
UNCLEAR = "unclear"


def request(path):
    command = ["gh", "api", f"repos/{os.environ['GITHUB_REPOSITORY']}/{path}"]
    return json.loads(subprocess.run(command, check=True, stdout=subprocess.PIPE).stdout)


def get(path):
    return retried(request, path)


def listed(path, key):
    """Return the entries of all pages. Raise an error if they are not as many as GitHub says."""
    return retried(read_pages, path, key)


def read_pages(path, key):
    """GitHub needs too long for 100 jobs with their steps, so ask for fewer."""
    found = {}
    for page in count(1):
        answer = request(f"{path}&per_page=30&page={page}")
        found.update({entry["id"]: entry for entry in answer[key]})
        if len(answer[key]) < 30:
            break
    if len(found) != answer["total_count"]:
        raise ValueError(f"{path}: {len(found)} of {answer['total_count']} entries")
    return list(found.values())


def own_run():
    return get(f"actions/runs/{os.environ['GITHUB_RUN_ID']}")


def newest_commit(branch):
    return get(f"git/ref/heads/{branch}")["object"]["sha"]


def runs_at(own, commit):
    """Return the runs of the same workflow and branch at a commit."""
    query = f"branch={own['head_branch']}&head_sha={commit}"
    return listed(f"actions/workflows/{own['workflow_id']}/runs?{query}", "workflow_runs")


def pushed_along(branch, commits):
    """Return the commits that came to the branch before the last one of the same push, so that no run started for them."""
    pushes = [(push["before"], push["after"]) for push in get(f"activity?ref=refs/heads/{branch}&per_page=100")]
    along = {commit for before, after in pushes if before in commits and after in commits
             for commit in commits[commits.index(after):commits.index(before)]}
    return along - {commit for push in pushes for commit in push}


def jobs(run_id):
    """Return the jobs of all attempts of a run. A re-run of failed jobs lists the others again, with their old result."""
    return listed(f"actions/runs/{run_id}/jobs?filter=all", "jobs")


def is_by_hand(run):
    """Did a person start the run? new-minecraft.yml starts one after its merge, because that does not count as a push."""
    return run["event"] == "workflow_dispatch" and run["actor"]["login"] != "github-actions[bot]"


def base_commit(own, commits):
    """Return the commit that the versions are compared with, and whether it is certain that nothing before it is missing.

    Go back over the commits of main, from the own one, while it is certain that their runs left their jars to a later
    run, or that they never had one. A deleted run is not certain. Runs that were started by hand never take over jars,
    so they do not count.
    """
    stop_if_taken_over(own)
    along = pushed_along(own["head_branch"], commits)
    for commit in commits:
        runs = [run for run in runs_at(own, commit) if not is_by_hand(run)]
        if commit == own["head_sha"] and not is_by_hand(own):
            runs = without(own, runs)
            if not runs:
                continue
        if not runs and commit in along:
            continue
        states = {state(run, jobs(run["id"])) for run in runs} or {UNKNOWN}
        if UNFINISHED in states and PLANNED not in states:
            sys.exit(f"::error::Another run of {commit} is not finished. Re-run this one after it.")
        if states != {NOT_PLANNED}:
            return commit, PLANNED in states
    return commits[-1], False


def stop_if_taken_over(own):
    """Later runs may have taken over the jars of a run that failed before its plan. They can be deleted, so do not ask."""
    attempts = own["run_attempt"] - 1
    if attempts == 0 or is_by_hand(own):
        return
    before = [job for job in jobs(own["id"]) if job["run_attempt"] <= attempts]
    result = state({"status": "completed", "run_attempt": attempts}, before)
    if result == UNKNOWN:
        sys.exit("::error::GitHub does not show what the earlier attempts of this run did, so nothing is uploaded. " + BY_HAND)
    if result == NOT_PLANNED and newest_commit(own["head_branch"]) != own["head_sha"]:
        sys.exit("::error::main has newer commits, and the run of the newest one uploads what is missing. If that one "
                 "failed, re-run it instead of this one.")


def without(own, runs):
    """Leave out the own run. If GitHub does not list it, the list is not complete."""
    others = [run for run in runs if run["id"] != own["id"]]
    if len(others) == len(runs):
        sys.exit("::error::GitHub does not list this run. Re-run the failed jobs later.")
    return others


def state(run, run_jobs):
    """Judge a run by its plan job, which GitHub also shows if it was skipped."""
    results = {job["conclusion"] for job in run_jobs if job["name"] == PLAN_JOB}
    if "success" in results:
        return PLANNED
    if run["status"] != "completed":
        return UNFINISHED
    has_ended = results <= {"skipped", "failure", "cancelled", "timed_out"}
    return NOT_PLANNED if has_ended and shows_attempts(run["run_attempt"], run_jobs) else UNKNOWN


def shows_attempts(attempts, run_jobs):
    """Does GitHub show the jobs of every attempt up to this one?"""
    return {job["run_attempt"] for job in run_jobs if job["name"] == PLAN_JOB} >= set(range(1, attempts + 1))


def uploads_until(attempt, run_jobs):
    """Return what the attempts up to this one did with each jar. Without the jobs of an attempt, it is not clear."""
    found = {}
    for job in run_jobs:
        if job["name"].startswith(UPLOAD) and job["status"] == "completed" and job["run_attempt"] <= attempt:
            found.setdefault(job["name"].removeprefix(UPLOAD), set()).add(result(job))
    otherwise = NOT_STORED if shows_attempts(attempt, run_jobs) else UNCLEAR
    return defaultdict(lambda: otherwise, {
        jar: next((known for known in (STORED, UNCLEAR) if known in results), otherwise) for jar, results in found.items()})


def result(job):
    """Judge a finished upload job. If it stopped without a result of its steps, it can have sent the jar."""
    if not job["steps"]:
        never_started = job["conclusion"] in ("cancelled", "skipped") and not job["runner_id"]
        return NOT_STORED if never_started else UNCLEAR
    steps = {step["name"]: step["conclusion"] for step in job["steps"]}
    if steps.get("Set up job") == "failure":
        return NOT_STORED
    match steps.get(SEND_STEP), steps.get(REFUSED_STEP):
        case ("success", "skipped") if job["conclusion"] == "success":
            return STORED
        case ("skipped", _) | ("success", "failure"):
            return NOT_STORED
    return UNCLEAR
