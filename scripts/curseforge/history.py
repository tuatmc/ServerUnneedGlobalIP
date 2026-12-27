"""What earlier runs of the release workflow did, read from GitHub."""

import json
import os
import subprocess
import sys
from itertools import count
from pathlib import Path

sys.path.append(str(Path(__file__).resolve().parents[1] / "minecraft"))
from download import retried

# These names are in release.yml, too
PLAN_JOB = "Plan the uploads"
SEND_STEP = "Send the jar"
REFUSED_STEP = "Fail if CurseForge refused the jar"

STORED = "stored"
NOT_STORED = "not stored"
UNCLEAR = "unclear"


def runs():
    """Yield the runs on main, from the newest."""
    return pages("actions/workflows/release.yml/runs?branch=main", "workflow_runs")


def jobs(run_id):
    """Yield the jobs of all attempts of a run. A re-run of failed jobs lists the others again, with their old result."""
    return pages(f"actions/runs/{run_id}/jobs?filter=all", "jobs")


def pages(path, key):
    """Yield the entries of all pages. GitHub needs too long for 100 jobs with their steps, so ask for fewer."""
    for page in count(1):
        entries = retried(request, f"{path}&per_page=30&page={page}")[key]
        yield from entries
        if len(entries) < 30:
            return


def request(path):
    command = ["gh", "api", f"repos/{os.environ['GITHUB_REPOSITORY']}/{path}"]
    return json.loads(subprocess.run(command, check=True, stdout=subprocess.PIPE).stdout)


def is_planned(run_jobs):
    """Did the run get as far as deciding what it uploads? From then on, only this run uploads these jars."""
    return any(job["name"] == PLAN_JOB and job["conclusion"] == "success" for job in run_jobs)


def base_commit(own, found, jobs_of):
    """Return the commit that the versions are compared with, given all runs from the newest.

    This is the commit of the last run that planned its uploads, or of the oldest known run if none did. Stop if a newer
    run planned first, because it has taken over the jars of this one.
    """
    newer = [run for run in found if run["run_number"] > own["run_number"]]
    older = [run for run in found if run["run_number"] < own["run_number"]]
    if newer and not is_planned(jobs_of(own["id"])) and any(is_planned(jobs_of(run["id"])) for run in newer):
        sys.exit("::error::A newer run has taken over the jars of this one, so there is nothing to do here.")
    planned = (run for run in older if is_planned(jobs_of(run["id"])))
    return next(planned, found[-1])["head_sha"]


def result_before(name, attempt, run_jobs):
    """Return what the attempts before this one did with the jar of a job."""
    results = {result(job) for job in run_jobs if job["name"] == name and job["run_attempt"] < attempt}
    return next((known for known in (STORED, UNCLEAR) if known in results), NOT_STORED)


def result(job):
    """Judge a finished job. A job that stopped without a result of its steps can have sent the jar."""
    if not job["steps"]:
        return NOT_STORED if job["conclusion"] in ("cancelled", "skipped") else UNCLEAR
    steps = {step["name"]: step["conclusion"] for step in job["steps"]}
    if steps.get("Set up job") == "failure":
        return NOT_STORED
    match steps.get(SEND_STEP), steps.get(REFUSED_STEP):
        case ("success", "skipped"):
            return STORED
        case ("skipped", _) | ("success", "failure"):
            return NOT_STORED
    return UNCLEAR
