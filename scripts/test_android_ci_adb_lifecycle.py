# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Synthetic ADB lifecycle regressions; no device or real test output needed."""
import collections
import unittest
from android_ci_test_parity import adb_results


def event(name, code):
    return (f"INSTRUMENTATION_STATUS: class=X\nINSTRUMENTATION_STATUS: test={name}\n"
            f"INSTRUMENTATION_STATUS_CODE: {code}\n")


END = "INSTRUMENTATION_CODE: -1\n"


class AdbLifecycleTests(unittest.TestCase):
    def test_normal_started_test(self):
        self.assertEqual(adb_results(event("a", 1) + event("a", 0) + END),
                         collections.Counter({("X", "a", "pass"): 1}))

    def test_legacy_terminal_only_and_skipped(self):
        self.assertEqual(adb_results(event("a", 0) + event("b", -3) + END),
                         collections.Counter({("X", "a", "pass"): 1, ("X", "b", "skip"): 1}))

    def test_repeated_complete_identity(self):
        self.assertEqual(adb_results((event("a", 1) + event("a", 0)) * 2 + END),
                         collections.Counter({("X", "a", "pass"): 2}))

    def test_dangling_start_after_pass(self):
        with self.assertRaisesRegex(ValueError, "Unfinished"):
            adb_results(event("a", 0) + event("b", 1) + END)

    def test_mismatched_terminal(self):
        with self.assertRaisesRegex(ValueError, "does not match"):
            adb_results(event("a", 1) + event("b", 0) + END)

    def test_overlapping_starts(self):
        with self.assertRaisesRegex(ValueError, "overlapping"):
            adb_results(event("a", 1) + event("b", 1) + event("b", 0) + END)

    def test_start_missing_identity(self):
        with self.assertRaisesRegex(ValueError, "Invalid"):
            adb_results("INSTRUMENTATION_STATUS_CODE: 1\n" + event("a", 0) + END)

    def test_terminal_after_completion(self):
        with self.assertRaisesRegex(ValueError, "after completion"):
            adb_results(event("a", 0) + END + event("b", 0))

    def test_partial_identity_at_completion(self):
        with self.assertRaisesRegex(ValueError, "Unfinished"):
            adb_results(event("a", 0) + "INSTRUMENTATION_STATUS: class=X\n" + END)

    def test_duplicate_completion(self):
        with self.assertRaises(ValueError):
            adb_results(event("a", 0) + END + END)

    def test_partial_identity_cannot_be_overwritten_by_the_next_test(self):
        for field in ("class=Lost", "test=missing"):
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Duplicate"):
                adb_results(f"INSTRUMENTATION_STATUS: {field}\n" + event("a", 0) + END)

    def test_invalid_markers_do_not_disappear_among_valid_records(self):
        for marker in ("INSTRUMENTATION_STATUS_CODE:", "INSTRUMENTATION_STATUS_CODE: a",
                       "INSTRUMENTATION_STATUS_CODE: 0x", "INSTRUMENTATION_CODE: -1 extra",
                       "INSTRUMENTATION_CODE: ０"):
            with self.subTest(marker=marker), self.assertRaisesRegex(ValueError, "Malformed"):
                adb_results(event("a", 0) + marker + "\n" + END)

    def test_aborted_run_with_valid_results_is_not_complete(self):
        for marker in ("INSTRUMENTATION_ABORTED: process stopped",
                       "INSTRUMENTATION_FAILED: runner", "INSTRUMENTATION_RESULT: shortMsg=crash"):
            with self.subTest(marker=marker), self.assertRaisesRegex(ValueError, "failure"):
                adb_results(event("a", 0) + marker + "\n" + END)

    def test_declared_total_includes_all_terminal_statuses_and_repeated_tests(self):
        def result(code):
            return "INSTRUMENTATION_STATUS: numtests=3\n" + event("a", code)
        raw = result(1) + result(0) + result(-3) + result(-4) + END
        self.assertEqual(adb_results(raw.replace("\n", "\r\n")),
                         collections.Counter({("X", "a", "pass"): 1, ("X", "a", "skip"): 2}))

    def test_partial_or_inconsistent_declared_run_is_rejected(self):
        start = "INSTRUMENTATION_STATUS: numtests=2\n" + event("a", 1)
        with self.assertRaisesRegex(ValueError, "declared 2.*observed 1"):
            adb_results(start + event("a", 0) + END)
        with self.assertRaisesRegex(ValueError, "Inconsistent"):
            adb_results(start + "INSTRUMENTATION_STATUS: numtests=1\n" + event("a", 0) + END)

    def test_invalid_declared_count_or_incomplete_final_bundle(self):
        for count in ("", "1.0", "１", "-1", "1 extra"):
            with self.subTest(count=count), self.assertRaisesRegex(ValueError, "Invalid"):
                adb_results(f"INSTRUMENTATION_STATUS: numtests={count}\n" + event("a", 0) + END)
        with self.assertRaisesRegex(ValueError, "Unfinished"):
            adb_results(event("a", 0) + "INSTRUMENTATION_STATUS: numtests=1\n" + END)


if __name__ == "__main__":
    unittest.main()
