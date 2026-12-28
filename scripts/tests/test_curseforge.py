"""Which jars are uploaded to CurseForge, with which marks, and what happens after each answer. Uses a local server."""

import base64
import contextlib
import io
import json
import os
import re
import subprocess
import sys
import tempfile
import threading
import unittest
from datetime import UTC, datetime, timedelta
from http.client import HTTPConnection
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from unittest import mock

SCRIPTS = Path(__file__).resolve().parents[1]
sys.path += [str(SCRIPTS / folder) for folder in ("curseforge", "minecraft", "compatibility")]
import add_versions
import api
import files
import history
import keep
import modules
import mojang
import plan
import prepare
import send
import targets
from history import NOT_STORED, STORED, UNCLEAR, uploads_until
from modules import Module
from versions import raised_since

TOKEN = "secret-token"
DECLARATION = "version={}\nchangelog={}\ncore=java21\nminecraftRange=[26.4,)\nnewestMinecraft={}\n"

# The runs of the release workflow on main on 2026-12-28, from the oldest: event, actor and attempts. They are from before
# the uploads, so none has a plan job
OLD_RUNS = [
    ("push", "person", 1),
    ("workflow_dispatch", "person", 1),
    *[("push", "person", 1)] * 5,
    ("workflow_dispatch", "github-actions[bot]", 1),
    ("workflow_dispatch", "github-actions[bot]", 1),
    *[("push", "person", 1)] * 5,
    ("push", "renovate[bot]", 1),
    ("push", "person", 2),
    ("push", "renovate[bot]", 1),
    ("push", "person", 2),
    *[("push", "person", 1)] * 3,
    ("push", "renovate[bot]", 2),
    ("push", "person", 2),
    *[("push", "renovate[bot]", 1)] * 2,
]


class Repository(unittest.TestCase):
    """A repository with a main branch and one module."""

    def setUp(self):
        super().setUp()
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.addCleanup(os.chdir, os.getcwd())
        os.chdir(directory.name)
        self.enterContext(mock.patch.object(modules, "ROOT", Path(directory.name)))
        self.enterContext(mock.patch.dict(os.environ, {"GITHUB_STEP_SUMMARY": ""}))
        self.git("init", "-q")

    def git(self, *arguments):
        identity = ["-c", "user.name=test", "-c", "user.email=test@localhost", "-c", "commit.gpgsign=false"]
        return subprocess.run(["git", *identity, *arguments], check=True, stdout=subprocess.PIPE, text=True).stdout.strip()

    def declare(self, runtime, version, changelog=None, newest="26.4"):
        file = Path(runtime, "26.4", "gradle.properties")
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(DECLARATION.format(version, changelog or f"New in {version}.", newest))

    def commit(self):
        self.git("add", "-A")
        self.git("commit", "-qm", "test", "--allow-empty")
        return self.git("rev-parse", "HEAD")


class RaisedJars(Repository):

    def setUp(self):
        super().setUp()
        self.declare("Fabric", "1.0.9", "First.")
        self.declare("Forge", "1.0.0", "First.")
        self.before = self.commit()

    def raised(self, commit=None):
        self.commit()
        return [[module.runtime for module in found] for found in raised_since(commit or self.before)]

    def test_only_new_modules_and_higher_versions_count(self):
        self.declare("Fabric", "1.0.10", "Second.")
        self.declare("Forge", "1.0.0", "First.", newest="26.5")
        self.declare("NeoForge", "1.0.0", "First.")
        self.assertEqual([["Fabric", "NeoForge"], []], self.raised())

    def test_a_lower_version_or_only_another_changelog_uploads_nothing(self):
        self.declare("Fabric", "1.0.8", "Undone.")
        self.declare("Forge", "1.0.0", "Better text.")
        self.assertEqual([[], []], self.raised())

    def test_a_version_that_comes_back_after_a_revert_is_reported_but_not_uploaded(self):
        self.git("rm", "-qr", "Forge")
        self.declare("Fabric", "1.0.8")
        reverted = self.commit()
        self.declare("Fabric", "1.0.9", "First.")
        self.declare("Forge", "1.0.0", "First.")
        self.assertEqual([[], ["Fabric", "Forge"]], self.raised(reverted))
        self.declare("Fabric", "1.0.10")
        self.assertEqual([["Fabric"], ["Forge"]], self.raised(reverted))

    def test_a_raised_version_with_the_old_changelog_stops(self):
        self.declare("Fabric", "1.1.0", "First.")
        with self.assertRaisesRegex(SystemExit, "Fabric/26.4$"):
            self.raised()


class EarlierRuns(Repository):
    """The jars that a run uploads, with an answer of GitHub for every run and its jobs."""

    def setUp(self):
        super().setUp()
        self.runs, self.jobs, self.pushes = [], {}, []
        self.enterContext(mock.patch.object(history, "request", self.answer))
        self.enterContext(mock.patch.object(history, "retried", lambda action, *arguments: action(*arguments)))
        for event, actor, attempt in OLD_RUNS:
            self.add(self.commit(), plan=None, event=event, actor=actor, attempt=attempt)
        self.declare("Forge", "1.0.0")
        self.declare("Fabric", "1.0.0")
        self.first = self.add(self.commit())

    def add(self, commit, plan="success", event="push", actor="person", attempt=1):
        """Add a finished run. The plan is the result of its plan job, or None if it has no such job."""
        number = len(self.runs) + 1
        self.pushes.append({"before": self.pushes[-1]["after"] if self.pushes else "0" * 40, "after": commit})
        self.runs.append({"id": number, "workflow_id": 9, "head_branch": "main", "head_sha": commit, "event": event,
                          "actor": {"login": actor}, "status": "completed", "run_attempt": attempt})
        names = {"build": "success", **({history.PLAN_JOB: plan} if plan else {})}
        self.jobs[number] = [{"id": index, "name": name, "conclusion": result, "run_attempt": 1}
                             for index, (name, result) in enumerate(names.items())]
        return self.runs[-1]

    def answer(self, path):
        if path.startswith("git/ref"):
            return {"object": {"sha": self.runs[-1]["head_sha"]}}
        if path.startswith("activity"):
            return self.pushes
        if found := re.match(r"actions/runs/(\d+)/jobs", path):
            return {"total_count": len(self.jobs[int(found[1])]), "jobs": self.jobs[int(found[1])]}
        commit = re.search(r"head_sha=(\w+)", path)[1]
        found = [run for run in self.runs if run["head_sha"] == commit]
        return {"total_count": len(found), "workflow_runs": found}

    def uploads(self, own, *listed):
        """Return the jars that a run uploads, and what it warns about."""
        self.git("checkout", "-q", own["head_sha"])
        own["status"] = "in_progress"
        with contextlib.redirect_stderr(io.StringIO()) as log:
            found = plan.release(own, modules.named(listed))
        own["status"] = "completed"
        return [module.runtime for module in found], log.getvalue().count("::warning::")

    def push(self, forge=None, **values):
        if forge:
            self.declare("Forge", forge)
        return self.add(self.commit(), **values)

    def test_the_first_run_uploads_everything_without_a_warning(self):
        self.assertEqual((["Fabric", "Forge"], 0), self.uploads(self.first))
        self.jobs[self.first["id"]][1]["conclusion"] = "skipped"
        self.assertEqual((["Fabric", "Forge"], 0), self.uploads(self.push()))

    def test_a_push_uploads_what_was_raised_since_the_last_plan(self):
        self.assertEqual(([], 0), self.uploads(self.push(plan="skipped")))
        self.assertEqual((["Forge"], 0), self.uploads(self.push("1.0.1", plan="skipped")))
        self.assertEqual((["Forge"], 0), self.uploads(self.push(plan="failure")))
        self.assertEqual((["Forge"], 0), self.uploads(self.push()))
        self.assertEqual(([], 0), self.uploads(self.push()))

    def test_what_github_does_not_show_counts_as_uploaded_with_a_warning(self):
        jobs = self.jobs[self.first["id"]]
        for damage in (lambda: jobs[1].update(name="Renamed"), jobs.clear, lambda: self.runs.remove(self.first)):
            damage()
            for version, expected in ((None, []), ("1.0.1", ["Forge"])):
                self.assertEqual((expected, 1), self.uploads(self.push(version)))
                self.runs.pop()
            self.git("reset", "-q", "--hard", self.first["head_sha"])

    def test_jars_of_earlier_commits_in_the_same_push_are_uploaded(self):
        self.declare("Forge", "1.0.1")
        self.commit()
        self.declare("Fabric", "1.0.1")
        self.commit()
        self.assertEqual((["Fabric", "Forge"], 0), self.uploads(self.push(plan="skipped")))
        later = self.push()
        self.assertEqual((["Fabric", "Forge"], 0), self.uploads(later))
        self.pushes.clear()
        self.assertEqual(([], 1), self.uploads(later))

    def test_a_run_without_the_jobs_of_an_attempt_counts_as_uploaded(self):
        self.first["run_attempt"] = 2
        self.jobs[self.first["id"]][1]["conclusion"] = "skipped"
        self.assertEqual(([], 1), self.uploads(self.push()))

    def test_a_push_after_all_history_has_expired_uploads_only_its_own_jars(self):
        self.runs.clear()
        self.assertEqual((["Forge"], 1), self.uploads(self.push("1.0.1")))

    def test_an_incomplete_answer_stops(self):
        own = self.push("1.0.1")
        self.runs.append(own)
        self.assertRaises(ValueError, self.uploads, own)

    def test_a_re_run_uploads_only_if_no_later_run_can_have_taken_over(self):
        failed = self.push("1.0.1", plan="skipped", attempt=2)
        self.assertEqual((["Forge"], 0), self.uploads(failed))
        later = self.push()
        self.assertRaises(SystemExit, self.uploads, failed)
        self.jobs[later["id"]][1]["conclusion"] = "success"
        self.jobs[failed["id"]][1]["conclusion"] = "success"
        self.assertEqual((["Forge"], 0), self.uploads(failed))
        self.jobs[failed["id"]].clear()
        self.assertRaises(SystemExit, self.uploads, failed)

    def test_an_unfinished_run_stops_the_next_one(self):
        self.push("1.0.1", plan="skipped")["status"] = "queued"
        self.assertRaises(SystemExit, self.uploads, self.push())

    def test_a_start_by_hand_uploads_only_what_no_push_will_upload(self):
        by_hand = {"event": "workflow_dispatch", "commit": self.first["head_sha"]}
        self.assertEqual((["Forge"], 0), self.uploads(self.add(**by_hand), "Forge:26.4"))
        self.assertEqual(([], 1), self.uploads(self.add(**by_hand)))
        failed = self.push("1.0.1", plan="skipped")
        by_hand["commit"] = failed["head_sha"]
        self.assertRaises(SystemExit, self.uploads, self.add(**by_hand), "Forge:26.4")
        self.assertEqual((["Fabric"], 0), self.uploads(self.add(**by_hand), "Fabric:26.4"))
        self.assertEqual((["Forge"], 0), self.uploads(self.push()))

    def test_the_start_after_an_automatic_merge_counts_like_a_push(self):
        self.push("1.0.1", plan="skipped")
        started = {"event": "workflow_dispatch", "actor": "github-actions[bot]"}
        self.assertEqual((["Forge"], 0), self.uploads(self.push(**started)))
        self.assertEqual(([], 0), self.uploads(self.push(**started)))


class Marks(unittest.TestCase):

    def upload(self, runtime, **properties):
        properties = {"version": "1.0.0", "changelog": "Text.", **properties}
        releases = ["26.5", "26.4", "1.20.2", "1.20.1", "1.20", "1.19.4"]
        with mock.patch.object(Module, "properties", properties), mock.patch.object(targets, "releases", lambda: releases):
            return plan.upload(Module(runtime, "1.20"))

    def test_only_the_forge_jar_that_runs_on_neoforge_gets_both_loaders(self):
        both = self.upload("Forge", minecraftRange="[1.20,1.20.1]", neoForgeRange="[47.1.60,47.1.106]")
        self.assertEqual((["1.20", "1.20.1"], ["Forge", "NeoForge"], []),
                         (both["minecraft"], both["loaders"], both["dependencies"]))

    def test_an_open_range_ends_at_the_newest_checked_minecraft(self):
        fabric = self.upload("Fabric", minecraftRange="[1.20.2,)", newestMinecraft="26.4")
        self.assertEqual((["1.20.2", "26.4"], ["Fabric"], ["fabric-api"]),
                         (fabric["minecraft"], fabric["loaders"], fabric["dependencies"]))

    def test_ids_come_from_the_group_and_not_from_the_name_alone(self):
        types = [{"id": 1, "slug": "minecraft-1-20"}, {"id": 2, "slug": "addons"}, {"id": 3, "slug": "modloader"},
                 {"id": 4, "slug": "environment"}]
        found = [(9, 1, "1.20"), (8, 2, "1.20"), (7, 5, "1.20"), (6, 3, "Fabric"), (5, 4, "Client"), (4, 4, "Server")]
        versions = [{"id": number, "gameVersionTypeID": group, "name": name} for number, group, name in found]
        fabric = self.upload("Fabric", minecraftRange="[1.20]")
        (result, ) = prepare.prepared([fabric], prepare.group_ids(types, versions))
        self.assertEqual([9, 6, 5, 4], result["metadata"]["gameVersions"])
        with self.assertRaisesRegex(SystemExit, r"1.20 \(minecraft\)"):
            prepare.prepared([fabric], prepare.group_ids(types, versions[1:]))


class EarlierAttempts(unittest.TestCase):

    def before(self, *attempts):
        """Return the result for a jar after attempts: the result of the upload job, of its steps, and its runner."""
        shown = [(number, *attempt) for number, attempt in enumerate(attempts, 1) if attempt]
        return uploads_until(len(attempts), [
            {"name": name, "run_attempt": number, "conclusion": conclusion, "status": "completed",
             "steps": [{"name": step, "conclusion": result} for step, result in steps.items()],
             "runner_id": runner[0] if runner else 0}
            for number, conclusion, steps, *runner in shown for name in (history.PLAN_JOB, "Upload a.jar")])["a.jar"]

    def steps(self, sent, refused):
        return {"Send the jar": sent, "Fail if CurseForge refused the jar": refused}

    def test_a_jar_is_sent_again_only_if_it_surely_was_not_stored(self):
        stored = ("success", self.steps("success", "skipped"))
        refused = ("failure", self.steps("success", "failure"))
        unclear = ("failure", self.steps("failure", "skipped"))
        stopped_early = ("failure", self.steps("skipped", "skipped"))
        never_started = ("cancelled", {})
        lost_steps = ("cancelled", {}, 7)
        lost_runner = ("failure", {})
        no_setup = ("failure", {"Set up job": "failure"})
        cancelled = ("cancelled", self.steps("cancelled", "skipped"))
        cancelled_after_sending = ("cancelled", self.steps("success", "skipped"))
        for attempts in ([refused], [stopped_early], [never_started], [no_setup]):
            self.assertEqual(NOT_STORED, self.before(*attempts))
        for attempts in ([unclear], [lost_steps], [lost_runner], [cancelled], [cancelled_after_sending],
                         [unclear, stopped_early]):
            self.assertEqual(UNCLEAR, self.before(*attempts))
        self.assertEqual(STORED, self.before(refused, stored))
        self.assertEqual(UNCLEAR, self.before(refused, None, stopped_early))


class Server(unittest.TestCase):
    """A local CurseForge, which gives the next of the listed answers to each POST."""

    def setUp(self):
        super().setUp()
        self.answers, self.requests = [], []
        self.server = HTTPServer(("127.0.0.1", 0), self.handler())
        threading.Thread(target=self.server.serve_forever, args=[0.01], daemon=True).start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.server.shutdown)

    def handler(self):
        test = self

        class Handler(BaseHTTPRequestHandler):

            def do_POST(self):
                test.requests.append((self.path, self.headers, self.rfile.read(int(self.headers["Content-Length"]))))
                status, body, headers = test.answers.pop(0)
                if status:
                    self.send_response(status)
                    for name, value in {**headers, "Content-Length": len(body)}.items():
                        self.send_header(name, value)
                    self.end_headers()
                    self.wfile.write(body.encode())

            def log_message(self, *_):
                pass
        return Handler

    def connect(self, *_, **__):
        return HTTPConnection("127.0.0.1", self.server.server_port, timeout=10)


class Answers(Server):

    def send(self, *answers):
        self.answers = [(*answer, {})[:3] for answer in answers]
        self.requests.clear()
        self.pauses = []
        with contextlib.redirect_stderr(io.StringIO()):
            return send.send(lambda: api.post_file(TOKEN, "42", {"changelog": "Ä"}, "a.jar", b"\r\nPK", self.connect),
                             sleep=self.pauses.append)

    def test_a_file_id_means_stored(self):
        self.assertEqual(STORED, self.send((200, '{"id": 7}'))[0])
        (path, headers, body), = self.requests
        self.assertEqual(("/api/projects/42/upload-file", TOKEN), (path, headers["X-Api-Token"]))
        self.assertIn(b'name="metadata"\r\nContent-Type: application/json\r\n\r\n{"changelog": "\\u00c4"}\r\n', body)
        self.assertIn(b'name="file"; filename="a.jar"\r\nContent-Type: application/java-archive\r\n\r\n\r\nPK\r\n', body)

    def test_a_refused_jar_is_not_sent_again_and_the_token_is_not_shown(self):
        result, message = self.send((403, f'{{"errorCode": 3, "errorMessage": "Token provided: {TOKEN}"}}'))
        self.assertEqual((NOT_STORED, 1), (result, len(self.requests)))
        self.assertNotIn(TOKEN, message)

    def test_only_a_busy_server_gets_the_jar_again(self):
        self.assertEqual(STORED, self.send((429, "", {"Retry-After": "7"}), (429, ""), (200, '{"id": 7}'))[0])
        self.assertEqual([7, 30], self.pauses)
        self.assertEqual(NOT_STORED, self.send(*[(429, "")] * 5)[0])

    def test_an_unclear_answer_is_never_followed_by_another_try(self):
        for answer in [(None, ""), (302, "", {"Location": "/"}), (200, "<html>"), (408, ""), (502, "<html>")]:
            with self.subTest(answer):
                self.assertEqual((UNCLEAR, 1), (self.send(answer)[0], len(self.requests)))

    def test_without_a_connection_nothing_was_stored(self):
        self.server.shutdown()
        self.server.server_close()
        self.assertEqual((NOT_STORED, 4), (self.send()[0], len(self.pauses)))

    def test_only_a_stored_jar_has_a_file_id(self):
        self.assertEqual((STORED, 7), send.send_for_id(lambda: (200, '{"id": 7}', None))[::2])
        self.assertEqual((NOT_STORED, None), send.send_for_id(lambda: (403, '{"id": 7}', None))[::2])


class FilesOnCurseForge(Repository, Server):
    """Two published jars, whose files are recorded, and a new Minecraft 26.5."""

    IDS = {("minecraft", "26.4"): [40], ("minecraft", "26.5"): [50], ("modloader", "Fabric"): [1],
           ("modloader", "Forge"): [2], ("environment", "Client"): [3], ("environment", "Server"): [4]}

    def setUp(self):
        super().setUp()
        for runtime in ("Fabric", "Forge"):
            self.declare(runtime, "1.0.0")
        commit = self.commit()
        self.entries = {f"{runtime}/26.4": {"version": "1.0.0", "file": file, "minecraft": ["26.4"], "commit": commit}
                        for runtime, file in (("Fabric", 7), ("Forge", 8))}
        self.ids = dict(self.IDS)
        self.age = timedelta(days=1)
        self.enterContext(mock.patch.dict(os.environ, {
            "CURSEFORGE_TOKEN": TOKEN, "CURSEFORGE_PROJECT_ID": "42",
            "GITHUB_SHA": commit, "MINECRAFT": '["26.4", "26.5"]'}))
        for owner, name, value in (
                (api, "HTTPSConnection", self.connect), (files, "request", self.github),
                (add_versions, "curseforge_ids", lambda: self.ids),
                (targets, "releases", lambda: ["26.5", "26.4.1", "26.4"]),
                (add_versions, "release_time", lambda _: datetime.now(UTC) - self.age)):
            self.enterContext(mock.patch.object(owner, name, value))

    def github(self, _, *options, body=None):
        if options:
            self.assertEqual("abc", json.loads(body)["sha"])
            self.entries = json.loads(base64.b64decode(json.loads(body)["content"]))
        return {"sha": "abc", "content": base64.encodebytes(files.text(self.entries).encode()).decode()}

    def add(self, *answers):
        """Return whether the run is green, its log, and the metadata of its requests."""
        self.answers = [(*answer, {}) for answer in answers]
        self.requests.clear()
        self.commit()
        with contextlib.redirect_stdout(io.StringIO()) as log:
            try:
                add_versions.main()
                is_green = True
            except SystemExit:
                is_green = False
        self.assertEqual({"/api/projects/42/update-file"} if self.requests else set(), {path for path, *_ in self.requests})
        sent = [json.loads(re.search(rb"\r\n\r\n(.*)\r\n--", body)[1]) for *_, body in self.requests]
        return is_green, log.getvalue(), sent

    def versions(self):
        return [entry["minecraft"] for entry in self.entries.values()]

    def test_a_new_version_is_sent_with_everything_else_and_recorded(self):
        self.ids["minecraft", "26.4.1"] = [41]
        self.declare("Forge", "1.0.0", newest="26.5")
        Path("gradle").mkdir()
        Path("gradle/libs.versions.toml").write_text("loom")
        is_green, _, sent = self.add((200, '{"id": 8}'))
        self.assertEqual((True, [{"fileID": 8, "gameVersions": [40, 41, 50, 2, 3, 4]}]), (is_green, sent))
        self.assertEqual([["26.4"], ["26.4", "26.4.1", "26.5"]], self.versions())
        self.assertEqual((True, "", []), self.add())

    def test_nothing_is_sent_for_another_jar_than_the_one_on_curseforge(self):
        self.declare("Forge", "1.0.1", newest="26.5")
        self.declare("Fabric", "1.0.0", newest="26.5")
        Path("core/java21").mkdir(parents=True)
        Path("core/java21/Mod.java").write_text("changed")
        is_green, log, sent = self.add()
        self.assertEqual((False, []), (is_green, sent))
        self.assertRegex(log, r"1\.0\.0-fabric\.jar: .* the code changed")
        self.assertRegex(log, r"1\.0\.1-forge\.jar: The file ID is not known")
        del self.entries["Forge/26.4"]
        self.assertIn("forge.jar: The file ID is not known", self.add()[1])

    def test_a_version_that_curseforge_does_not_list_is_an_error_only_after_some_days(self):
        self.declare("Forge", "1.0.0", newest="26.5")
        is_green, log, sent = self.add((200, '{"id": 8}'))
        self.assertEqual((True, [40, 50, 2, 3, 4]), (is_green, sent[0]["gameVersions"]))
        self.assertIn("does not list Minecraft 26.4.1 yet", log)
        self.age = timedelta(days=4)
        self.assertEqual((False, []), self.add()[::2])

    def test_an_unconfirmed_answer_changes_no_record_and_does_not_stop_the_next_jar(self):
        self.ids["minecraft", "26.4.1"] = [41]
        for runtime in ("Fabric", "Forge"):
            self.declare(runtime, "1.0.0", newest="26.5")
        is_green, log, sent = self.add((500, TOKEN), (200, '{"id": 9}'))
        self.assertEqual((False, 2, [["26.4"], ["26.4"]]), (is_green, len(sent), self.versions()))
        self.assertNotIn(TOKEN, log)

    def test_a_commit_that_does_not_have_the_version_does_not_switch_the_guard_off(self):
        old = self.entries["Forge/26.4"]["commit"]
        self.declare("Forge", "1.0.1", newest="26.5")
        for commit in (old, "f" * 40, "HEAD"):
            self.entries["Forge/26.4"].update(version="1.0.1", commit=commit)
            is_green, log, sent = self.add()
            self.assertEqual((False, []), (is_green, sent))
            self.assertRegex(log, f'1.0.1-forge.jar: At the "commit" {commit} .* does not have the version 1.0.1')

    def test_a_faulty_entry_or_an_unknown_minecraft_does_not_stop_the_next_jar(self):
        commit = self.entries["Fabric/26.4"].pop("commit")
        self.ids["minecraft", "26.4.1"] = [41]
        self.declare("Forge", "1.0.0", newest="26.4.1")
        is_green, log, sent = self.add((200, '{"id": 8}'))
        self.assertEqual((False, [8]), (is_green, [metadata["fileID"] for metadata in sent]))
        self.assertRegex(log, "1.0.0-fabric.jar: The entry in .* lacks commit")
        self.entries["Fabric/26.4"].update(commit=commit, minecraft=["26.4", "26.4.1", "26.5"])
        self.declare("Fabric", "1.0.0", newest="26.9")
        self.declare("Forge", "1.0.0", newest="26.5")
        with mock.patch.object(add_versions, "release_time", mojang.release_time), \
                mock.patch.object(mojang, "download_json", lambda _: {"versions": []}):
            is_green, log, sent = self.add((200, '{"id": 8}'))
        self.assertEqual((False, [8]), (is_green, [metadata["fileID"] for metadata in sent]))
        self.assertIn("1.0.0-fabric.jar: Neither Mojang nor CurseForge lists Minecraft 26.9", log)

    def keep(self, version, file):
        self.declare("Forge", version, newest="26.5")
        with mock.patch.object(sys, "argv", ["keep.py", f"serverunneedglobalip-26.4-{version}-forge.jar", str(file)]):
            keep.main()
        return self.entries["Forge/26.4"]["file"]

    def test_an_upload_replaces_the_entry_unless_that_has_a_higher_version(self):
        self.assertEqual([9, 10], [self.keep("1.0.0", 9), self.keep("1.0.10", 10)])
        self.assertEqual(["26.4", "26.5"], self.entries["Forge/26.4"]["minecraft"])
        with self.assertRaisesRegex(SystemExit, "already has the version 1.0.10"):
            self.keep("1.0.9", 11)
        self.assertEqual(10, self.entries["Forge/26.4"]["file"])

    def test_a_jar_with_a_closed_range_is_not_kept(self):
        with mock.patch.object(Module, "newest_minecraft", None):
            self.assertEqual(8, self.keep("1.0.0", 9))


if __name__ == "__main__":
    unittest.main()
