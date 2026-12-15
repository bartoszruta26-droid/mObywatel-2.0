# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Check declared Gradle suite counts against parsed test records."""
import collections
import tempfile
import unittest
from pathlib import Path
from android_ci_test_parity import gradle_results


class GradleSuiteCountTests(unittest.TestCase):
    def parse(self, *reports):
        with tempfile.TemporaryDirectory() as root:
            for i, report in enumerate(reports):
                Path(root, f"TEST-{i}.xml").write_text(report, encoding="utf-8")
            return gradle_results(root)

    def test_exact_count(self):
        self.assertEqual(self.parse('<testsuite tests="1"><testcase classname="X" name="a"/></testsuite>'),
                         collections.Counter({("X", "a", "pass"): 1}))

    def test_legacy_missing_count(self):
        self.assertEqual(sum(self.parse('<testsuite><testcase classname="X" name="a"/></testsuite>').values()), 1)

    def test_partial_report(self):
        with self.assertRaisesRegex(ValueError, "count mismatch"):
            self.parse('<testsuite tests="2"><testcase classname="X" name="a"/></testsuite>')

    def test_extra_case(self):
        with self.assertRaisesRegex(ValueError, "count mismatch"):
            self.parse('<testsuite tests="0"><testcase classname="X" name="a"/></testsuite>')

    def test_invalid_counts(self):
        for value in ("", "-1", "+1", "1.5", "NaN", " 1"):
            with self.subTest(value=value), self.assertRaisesRegex(ValueError, "Invalid"):
                self.parse(f'<testsuite tests="{value}"><testcase classname="X" name="a"/></testsuite>')

    def test_nested_suites(self):
        report = ('<testsuite tests="2"><testsuite tests="1"><testcase classname="X" name="a"/></testsuite>'
                  '<testsuite tests="1"><testcase classname="X" name="b"/></testsuite></testsuite>')
        self.assertEqual(sum(self.parse(report).values()), 2)

    def test_incomplete_nested_suite(self):
        report = '<testsuite tests="1"><testsuite tests="2"><testcase classname="X" name="a"/></testsuite></testsuite>'
        with self.assertRaisesRegex(ValueError, "count mismatch"):
            self.parse(report)

    def test_multiple_files_and_empty_suite(self):
        report = '<testsuite tests="1"><testcase classname="X" name="a"/></testsuite>'
        self.assertEqual(self.parse(report, '<testsuite tests="0"/>', report),
                         collections.Counter({("X", "a", "pass"): 2}))

    def test_skipped_and_failed_cases_count(self):
        report = ('<testsuite tests="2"><testcase classname="X" name="a"><skipped/></testcase>'
                  '<testcase classname="X" name="b"><failure/></testcase></testsuite>')
        self.assertEqual(self.parse(report), collections.Counter({("X", "a", "skip"): 1, ("X", "b", "fail"): 1}))

    def test_only_empty_suites_rejected(self):
        with self.assertRaisesRegex(ValueError, "Empty"):
            self.parse('<testsuite tests="0"/>')


if __name__ == "__main__":
    unittest.main()
