# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Count validation for aggregate JUnit XML reports."""
import collections
import tempfile
import unittest
from pathlib import Path
from android_ci_test_parity import gradle_results


class AggregateCountsTests(unittest.TestCase):
    def parse(self, report):
        with tempfile.TemporaryDirectory() as root:
            Path(root, "TEST-aggregate.xml").write_text(report, encoding="utf-8")
            return gradle_results(root)

    def test_exact_total_and_child_counts(self):
        self.assertEqual(self.parse('<testsuites tests="2">'
                                    '<testsuite tests="1"><testcase classname="X" name="a"/></testsuite>'
                                    '<testsuite tests="1"><testcase classname="X" name="b"><skipped/></testcase></testsuite>'
                                    '</testsuites>'),
                         collections.Counter({("X", "a", "pass"): 1, ("X", "b", "skip"): 1}))

    def test_missing_aggregate_count_is_accepted(self):
        self.assertEqual(sum(self.parse('<testsuites><testsuite tests="1">'
                                        '<testcase classname="X" name="a"/></testsuite></testsuites>').values()), 1)

    def test_missing_suite_is_detected(self):
        with self.assertRaisesRegex(ValueError, "count mismatch"):
            self.parse('<testsuites tests="2"><testsuite tests="1">'
                       '<testcase classname="X" name="a"/></testsuite></testsuites>')

    def test_extra_suite_is_detected(self):
        with self.assertRaisesRegex(ValueError, "count mismatch"):
            self.parse('<testsuites tests="0"><testsuite tests="1">'
                       '<testcase classname="X" name="a"/></testsuite></testsuites>')

    def test_invalid_aggregate_counts(self):
        for value in ("", "-1", "+1", "1.5", "NaN", " 1"):
            with self.subTest(value=value), self.assertRaisesRegex(ValueError, "Invalid"):
                self.parse(f'<testsuites tests="{value}"><testsuite>'
                           '<testcase classname="X" name="a"/></testsuite></testsuites>')

    def test_bad_child_count_still_fails_with_matching_total(self):
        with self.assertRaisesRegex(ValueError, "count mismatch"):
            self.parse('<testsuites tests="1"><testsuite tests="2">'
                       '<testcase classname="X" name="a"/></testsuite></testsuites>')


if __name__ == "__main__":
    unittest.main()
