"""Which failures are reported, and where."""

import sys
import unittest
from pathlib import Path

sys.path.append(str(Path(__file__).resolve().parents[2] / ".github/scripts"))
from report_failures import actions


def title(jar, loader):
    return f"`{jar}.jar` failed the check with Fabric {loader} on Minecraft 1.21.1"


def report(jar, loader):
    return f"{title(jar, loader)}\n\nlog of {loader}\n"


def issue(number, state, text, body="", *comments):
    return {"number": number, "state": state, "title": text, "body": body, "comments": [{"body": c} for c in comments]}


class ReportFailures(unittest.TestCase):

    def test_the_failures_of_a_jar_become_one_issue(self):
        written = actions([report("a", 2), report("b", 1), report("a", 1)], [], "url")
        self.assertEqual([("issue", "create", "--title", title(jar, 1)) for jar in "ab"], [call for call, _ in written])
        self.assertEqual(f"Run: url\n\n{title('a', 1)}\n{title('a', 2)}\n\nThe first one:\n\nlog of 1\n", written[0][1])

    def test_a_new_failure_becomes_one_comment_on_the_open_issue(self):
        issues = [issue(7, "OPEN", title("a", 1)), issue(6, "CLOSED", title("a", 0)), issue(5, "OPEN", title("b", 0))]
        (call, text), = actions([report("a", 1), report("a", 2)], issues, "url")
        self.assertEqual(("issue", "comment", "7"), call)
        self.assertNotIn(title("a", 1), text)
        issues[0]["comments"].append({"body": text.replace("\n", "\r\n")})
        self.assertEqual([], actions([report("a", 1), report("a", 2)], issues, "url"))

    def test_a_closed_issue_stops_every_failure_it_names_and_no_other(self):
        reports = [report("a", 1), report("a", 2)]
        (_, text), = actions(reports, [], "url")
        closed = [issue(7, "CLOSED", title("a", 1), text)]
        self.assertEqual([], actions(reports, closed, "url"))
        (call, _), = actions([*reports, report("a", 3)], closed, "url")
        self.assertEqual(("issue", "create", "--title", title("a", 3)), call)

    def test_an_issue_about_another_jar_does_not_count(self):
        quoting = issue(7, "OPEN", "Something else", title("a", 1))
        self.assertEqual(1, len(actions([report("a", 1)], [quoting], "url")))


if __name__ == "__main__":
    unittest.main()
