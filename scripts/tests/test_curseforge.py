"""Which jars are uploaded to CurseForge, with which marks, and what happens after each answer. Uses a local server."""

import contextlib
import io
import os
import subprocess
import sys
import tempfile
import threading
import unittest
from http.client import HTTPConnection
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from unittest import mock

SCRIPTS = Path(__file__).resolve().parents[1]
sys.path += [str(SCRIPTS / folder) for folder in ("curseforge", "minecraft", "compatibility")]
import api
import modules
import plan
import prepare
import send
import targets
from history import NOT_STORED, STORED, UNCLEAR, base_commit, result_before
from modules import Module

TOKEN = "secret-token"
DECLARATION = "version={}\nchangelog={}\ncore=java21\nminecraftRange=[26.4,)\nnewestMinecraft={}\n"


class RaisedJars(unittest.TestCase):

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.addCleanup(os.chdir, os.getcwd())
        os.chdir(directory.name)
        self.enterContext(mock.patch.object(modules, "ROOT", Path(directory.name)))
        self.git("init", "-q")
        self.declare("Fabric", "1.0.9", "First.")
        self.declare("Forge", "1.0.0", "First.")
        self.before = self.commit()

    def git(self, *arguments):
        identity = ["-c", "user.name=test", "-c", "user.email=test@localhost", "-c", "commit.gpgsign=false"]
        return subprocess.run(["git", *identity, *arguments], check=True, stdout=subprocess.PIPE, text=True).stdout.strip()

    def declare(self, runtime, version, changelog, newest="26.4"):
        file = Path(runtime, "26.4", "gradle.properties")
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(DECLARATION.format(version, changelog, newest))

    def commit(self):
        self.git("add", "-A")
        self.git("commit", "-qm", "test", "--allow-empty")
        return self.git("rev-parse", "HEAD")

    def raised(self):
        self.commit()
        return [module.directory for module in plan.raised_since(self.before)]

    def test_only_new_modules_and_higher_versions_count(self):
        self.declare("Fabric", "1.0.10", "Second.")
        self.declare("Forge", "1.0.0", "First.", newest="26.5")
        self.declare("NeoForge", "1.0.0", "First.")
        self.assertEqual(["Fabric/26.4", "NeoForge/26.4"], self.raised())

    def test_a_lower_version_or_only_another_changelog_uploads_nothing(self):
        self.declare("Fabric", "1.0.8", "Undone.")
        self.declare("Forge", "1.0.0", "Better text.")
        self.assertEqual([], self.raised())

    def test_a_raised_version_with_the_old_changelog_stops(self):
        self.declare("Fabric", "1.1.0", "First.")
        with self.assertRaisesRegex(SystemExit, "Fabric/26.4$"):
            self.raised()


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


class EarlierRuns(unittest.TestCase):
    """Runs are numbered by their pushes, and run 3 is the current one."""

    def base(self, *planned):
        found = [{"id": number, "run_number": number, "head_sha": f"commit {number}"} for number in (4, 3, 2, 1)]

        def jobs_of(number):
            return [{"name": "Plan the listed uploads", "conclusion": "success"},
                    {"name": "Plan the uploads", "conclusion": "success" if number in planned else "skipped"}]
        return base_commit(found[1], found, jobs_of)

    def test_a_run_whose_check_failed_leaves_its_jars_to_the_next_one(self):
        self.assertEqual("commit 2", self.base(2, 1))
        self.assertEqual("commit 1", self.base(1))
        self.assertEqual("commit 1", self.base())

    def test_a_late_re_run_uploads_nothing_that_a_newer_run_has_taken_over(self):
        self.assertRaises(SystemExit, self.base, 4, 1)

    def test_a_re_run_of_all_jobs_keeps_the_jars_of_the_run(self):
        self.assertEqual("commit 1", self.base(4, 3, 1))


class EarlierAttempts(unittest.TestCase):

    def before(self, *attempts):
        return result_before("Upload a.jar", len(attempts) + 1, [
            {"name": name, "run_attempt": number, "conclusion": conclusion,
             "steps": [{"name": step, "conclusion": result} for step, result in steps.items()]}
            for number, (conclusion, steps) in enumerate(attempts, 1) for name in ("Upload a.jar", "Upload b.jar")])

    def steps(self, sent, refused):
        return {"Send the jar": sent, "Fail if CurseForge refused the jar": refused}

    def test_a_jar_is_sent_again_only_if_it_surely_was_not_stored(self):
        stored = ("success", self.steps("success", "skipped"))
        refused = ("failure", self.steps("success", "failure"))
        unclear = ("failure", self.steps("failure", "skipped"))
        stopped_early = ("failure", self.steps("skipped", "skipped"))
        never_started = ("cancelled", {})
        lost_runner = ("failure", {})
        no_setup = ("failure", {"Set up job": "failure"})
        cancelled = ("cancelled", self.steps("cancelled", "skipped"))
        for attempts in ([], [refused], [stopped_early], [never_started], [no_setup]):
            self.assertEqual(NOT_STORED, self.before(*attempts))
        for attempts in ([unclear], [lost_runner], [cancelled], [unclear, stopped_early]):
            self.assertEqual(UNCLEAR, self.before(*attempts))
        self.assertEqual(STORED, self.before(refused, stored))


class Answers(unittest.TestCase):

    def setUp(self):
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

    def send(self, *answers):
        self.answers = [(*answer, {})[:3] for answer in answers]
        self.requests.clear()
        self.pauses = []

        def connect():
            return HTTPConnection("127.0.0.1", self.server.server_port, timeout=10)
        with contextlib.redirect_stderr(io.StringIO()):
            return send.send(lambda: api.post_file(TOKEN, "42", {"changelog": "Ä"}, "a.jar", b"\r\nPK", connect),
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


if __name__ == "__main__":
    unittest.main()
