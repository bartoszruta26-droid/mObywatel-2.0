# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import unittest
from android_ci_instrumentation import validate_result


class InstrumentationResultTest(unittest.TestCase):
    def test_success(self):
        self.assertEqual(validate_result(
            "INSTRUMENTATION_STATUS_CODE: 1\nINSTRUMENTATION_STATUS_CODE: 0\n"
            "OK (1 test)\nINSTRUMENTATION_CODE: -1\n"), 1)

    def test_failure_even_with_success_final_code(self):
        with self.assertRaises(ValueError):
            validate_result("INSTRUMENTATION_STATUS_CODE: -2\nFAILURES!!!\nINSTRUMENTATION_CODE: -1")

    def test_no_tests(self):
        with self.assertRaises(ValueError):
            validate_result("OK (0 tests)\nINSTRUMENTATION_CODE: -1")

    def test_missing_completion(self):
        with self.assertRaises(ValueError):
            validate_result("INSTRUMENTATION_STATUS_CODE: 1\nINSTRUMENTATION_CODE: -1")

    def test_completed_and_skipped_tests_are_reported_separately(self):
        for skipped in ("-3", "-4"):
            with self.subTest(skipped=skipped):
                status = (
                    "INSTRUMENTATION_STATUS_CODE: 1\nINSTRUMENTATION_STATUS_CODE: 0\n"
                    f"INSTRUMENTATION_STATUS_CODE: 1\nINSTRUMENTATION_STATUS_CODE: {skipped}\n"
                )
                self.assertEqual(validate_result(
                    status + "OK (1 test)\nINSTRUMENTATION_CODE: -1\n"), 1)
                with self.assertRaisesRegex(ValueError, "test count"):
                    validate_result(status + "OK (2 tests)\nINSTRUMENTATION_CODE: -1\n")

    def test_success_summary_cannot_make_a_skipped_only_run_pass(self):
        for skipped in ("-3", "-4"):
            with self.subTest(skipped=skipped), self.assertRaises(ValueError):
                validate_result(
                    "INSTRUMENTATION_STATUS_CODE: 1\n"
                    f"INSTRUMENTATION_STATUS_CODE: {skipped}\n"
                    "OK (1 test)\nINSTRUMENTATION_CODE: -1\n")

    def test_count_mismatch(self):
        with self.assertRaises(ValueError):
            validate_result("INSTRUMENTATION_STATUS_CODE: 1\nINSTRUMENTATION_STATUS_CODE: 0\nOK (2 tests)\nINSTRUMENTATION_CODE: -1")


if __name__ == "__main__":
    unittest.main()
