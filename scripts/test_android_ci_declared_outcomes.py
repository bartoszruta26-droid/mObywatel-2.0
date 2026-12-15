# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Check explicit JUnit outcome counts without assuming missing attributes."""
import collections
import tempfile
import unittest
from pathlib import Path
from android_ci_test_parity import gradle_results


class DeclaredOutcomeTests(unittest.TestCase):
    def parse(self, report):
        with tempfile.TemporaryDirectory() as root:
            Path(root, "TEST-outcomes.xml").write_text(report, encoding="utf-8")
            return gradle_results(root)

    def test_explicit_outcomes_match_records(self):
        report = ('<testsuite tests="4" failures="1" errors="1" skipped="1">'
                  '<testcase classname="X" name="a"/>'
                  '<testcase classname="X" name="b"><failure/></testcase>'
                  '<testcase classname="X" name="c"><error/></testcase>'
                  '<testcase classname="X" name="d"><skipped/></testcase></testsuite>')
        self.assertEqual(self.parse(report), collections.Counter({
            ("X", "a", "pass"): 1, ("X", "b", "fail"): 1,
            ("X", "c", "fail"): 1, ("X", "d", "skip"): 1}))

    def test_declared_failures_without_failure_record_rejected(self):
        with self.assertRaisesRegex(ValueError, "failures count mismatch"):
            self.parse('<testsuite tests="1" failures="1">'
                       '<testcase classname="X" name="a"/></testsuite>')

    def test_declared_errors_without_error_record_rejected(self):
        with self.assertRaisesRegex(ValueError, "errors count mismatch"):
            self.parse('<testsuite tests="1" errors="1">'
                       '<testcase classname="X" name="a"/></testsuite>')

    def test_declared_zero_skips_with_skip_record_rejected(self):
        with self.assertRaisesRegex(ValueError, "skipped count mismatch"):
            self.parse('<testsuite tests="1" skipped="0">'
                       '<testcase classname="X" name="a"><skipped/></testcase></testsuite>')

    def test_invalid_outcome_counts_rejected(self):
        for attribute in ("failures", "errors", "skipped"):
            for value in ("-1", "1.5", "", " 0"):
                with self.subTest(attribute=attribute, value=value), self.assertRaisesRegex(ValueError, "Invalid"):
                    self.parse(f'<testsuite {attribute}="{value}">'
                               '<testcase classname="X" name="a"/></testsuite>')

    def test_nested_aggregate_outcomes_checked(self):
        with self.assertRaisesRegex(ValueError, "failures count mismatch"):
            self.parse('<testsuites tests="1" failures="1"><testsuite tests="1" failures="0">'
                       '<testcase classname="X" name="a"/></testsuite></testsuites>')

    def test_missing_outcome_counts_remain_supported(self):
        self.assertEqual(self.parse('<testsuite><testcase classname="X" name="a"><error/>'
                                    '</testcase></testsuite>'), collections.Counter({("X", "a", "fail"): 1}))


if __name__ == "__main__":
    unittest.main()
