"""Which differences between the ends of a range are shown."""

import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.append(str(Path(__file__).resolve().parents[1] / "compatibility"))
from differing import differing

PACKAGE = "org.spongepowered.asm.mixin.injection"
AT = '@At(value = "INVOKE", args = "a")'


def annotation(name, members):
    return f"package {PACKAGE}; public @interface {name} {{ {members} }}"


def mixin(name, annotations, body=""):
    return f"import {PACKAGE}.*; class {name} {{ {annotations} void method() {{ {body} }} }}"


def compile_end(directory, at, sources):
    """Compile the mixins with an at of this type. The annotations are left out, like in the mod."""
    sources = {
        "At": annotation("At", "String value(); String[] args() default {};"),
        "ModifyArg": annotation("ModifyArg", f"String[] method(); {at} at(); int index() default -1;"),
        "Other": annotation("Other", f"{at} at();"),
        **sources,
    }
    source, classes = directory / "source", directory / "classes"
    source.mkdir(parents=True)
    for name, text in sources.items():
        (source / f"{name}.java").write_text(text)
    javac = Path(os.environ["JAVA_HOME"], "bin/javac")
    subprocess.run([javac, "-d", classes, *source.iterdir()], check=True)
    for file in (classes / PACKAGE.replace(".", "/")).iterdir():
        file.unlink()
    return classes


class Differing(unittest.TestCase):

    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.directory = Path(temporary.name)

    def test_only_the_list_of_modify_arg_is_left_out(self):
        modify_arg = f'@ModifyArg(method = "a", at = {AT}, index = 1)'
        same = {"Harmless": mixin("Harmless", modify_arg)}
        oldest = compile_end(self.directory / "oldest", "At", {
            **same,
            "Code": mixin("Code", modify_arg, "hashCode();"),
            "Index": mixin("Index", modify_arg),
            "Many": mixin("Many", modify_arg),
            "Another": mixin("Another", f"@Other(at = {AT})"),
            "Removed": "class Removed {}",
        })
        newest = compile_end(self.directory / "newest", "At[]", {
            **same,
            "Code": mixin("Code", modify_arg, "toString();"),
            "Index": mixin("Index", modify_arg.replace("1", "2")),
            "Many": mixin("Many", modify_arg.replace(AT, f"{{{AT}, {AT}}}")),
            "Another": mixin("Another", f"@Other(at = {AT})"),
            "Added": "class Added {}",
        })
        self.assertNotEqual(*((end / "Harmless.class").read_bytes() for end in (oldest, newest)))
        self.assertEqual(
            ["Added.class (only newest)", "Another.class", "Code.class", "Index.class", "Many.class",
             "Removed.class (only oldest)"],
            list(differing(oldest, newest)))

    def test_a_failed_comparison_is_not_no_difference(self):
        ends = [self.directory / "oldest", self.directory / "newest"]
        with self.assertRaises(FileNotFoundError):
            list(differing(*ends))
        for end in ends:
            end.mkdir()
            (end / "Broken.class").write_text(end.name)
        with self.assertRaises(subprocess.CalledProcessError):
            list(differing(*ends))


if __name__ == "__main__":
    unittest.main()
