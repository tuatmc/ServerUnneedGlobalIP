"""What happens when a new Minecraft is out, and the ranges that this needs."""

import contextlib
import io
import re
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

SCRIPTS = Path(__file__).resolve().parents[1]
sys.path += [str(SCRIPTS / "minecraft"), str(SCRIPTS.parent / ".github/scripts")]
import detect
import modules
import update
from changed import jar_properties
from loaders import Loader
from modules import RUNTIMES, Module, parse
from report_failures import actions

DECLARATION = """version={}
core=java21
minecraftRange={}
newestMinecraft={}
loaderRange=[0.18.4,)
newestLoader=0.20.1
fabricApiRange=[0.152.1+26.2,)
newestFabricApi=0.170.0+26.3
"""


class DeclaredRanges(unittest.TestCase):

    def test_only_the_newest_module_of_a_loader_has_no_upper_limit_and_no_ranges_overlap(self):
        for runtime in RUNTIMES:
            found = modules.modules(runtime)
            with self.subTest(runtime):
                self.assertIsNone(found[-1].end, f"{found[-1].directory} has an upper limit")
            for module, following in zip(found, found[1:]):
                with self.subTest(module.directory):
                    declared = module.properties["minecraftRange"]
                    end = re.fullmatch(r"\[(?:[^,]+,)?([\d.]+)[\])]", declared)
                    self.assertIsNotNone(end, f"{declared} has no upper limit")
                    last, start = parse(end[1]), parse(following.name)
                    self.assertTrue(last < start or last == start and declared.endswith(")"), f"{declared} overlaps")


class NewMinecraft(unittest.TestCase):

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.declare("26.2", "2.1.0", "[26.2,26.4)", "26.3")
        self.declare("26.4", "2.1.3", "[26.4,)", "26.4.1")
        self.releases = ["26.4.1", "26.4", "26.3", "26.2"]
        self.replace(modules, "ROOT", self.root)
        for user in (detect, update):
            self.replace(user, "releases", lambda: self.releases)
            self.replace(user, "find_loader", self.find_loader)

    def declare(self, name, *values):
        file = self.root / "Fabric" / name / "gradle.properties"
        file.parent.mkdir(parents=True)
        file.write_text(DECLARATION.format(*values))

    def replace(self, owner, name, value):
        patch = mock.patch.object(owner, name, value)
        patch.start()
        self.addCleanup(patch.stop)

    def find_loader(self, _, minecraft):
        api = f"0.180.0+{minecraft}"
        return Loader({"newestMinecraft": minecraft, "newestLoader": "0.21.0", "newestFabricApi": api}, "Fabric")

    def due(self, *proposed):
        return detect.find_updates("Fabric", [("Fabric", version) for version in proposed])

    def test_nothing_is_due_without_a_new_release(self):
        self.assertEqual([], self.due("26.4.1"))

    def test_patches_and_drops_are_in_the_range_of_the_newest_module(self):
        self.releases += ["26.4.2"]
        self.assertEqual(["26.4.2"], self.due())
        self.releases += ["26.5", "26.3.1"]
        self.assertEqual(["26.5", "26.3.1"], self.due())

    def test_only_older_releases_are_due_while_one_is_not_merged(self):
        self.releases += ["26.5", "26.6"]
        self.assertEqual([], self.due("26.5"))
        self.releases += ["26.4.2"]
        self.assertEqual(["26.4.2"], self.due("26.5"))

    def test_a_new_release_changes_nothing_that_goes_into_the_jar(self):
        module = Module("Fabric", "26.4")
        before = module.properties
        self.releases += ["26.5"]
        with mock.patch.object(sys, "argv", ["update.py", "Fabric", "26.5"]), contextlib.redirect_stdout(io.StringIO()):
            update.main()
        self.assertEqual("26.5", module.properties["newestMinecraft"])
        self.assertEqual(jar_properties(before), jar_properties(module.properties))

    def test_the_issue_says_what_to_do_only_for_the_new_minecraft(self):
        jar = Module("Fabric", "26.4").jar_name
        report = "`{}` failed the check with Fabric 0.21.0 on Minecraft {}\n\nlog\n"
        (_, text), = actions([report.format(jar, "26.5")], [], "url", "26.5")
        self.assertIn("such as `[26.4,26.5)`", text)
        self.assertIn("`Fabric/26.5` with `minecraftRange=[26.5,)` and `version=2.1.0`", text)
        (_, text), = actions([report.format(jar, "26.4")], [], "url", "26.5")
        self.assertNotIn("minecraftRange", text)


if __name__ == "__main__":
    unittest.main()
