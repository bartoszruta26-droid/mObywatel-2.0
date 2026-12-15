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


if __name__ == "__main__":
    unittest.main()
