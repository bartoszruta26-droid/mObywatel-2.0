# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import unittest
from scripts.estimate_qwen_kv_payload import context_for_kv_budget


class BudgetTest(unittest.TestCase):
    def setUp(self):
        self.report = {"result": "PREFIX_OBSERVED", "stopReason": "ALL_ENTRIES",
                       "observed": {"general.architecture": "qwen2", "qwen2.context_length": 8192,
                                    "qwen2.block_count": 2, "qwen2.embedding_length": 16,
                                    "qwen2.attention.head_count": 4, "qwen2.attention.head_count_kv": 2}}

    def test_round_down(self):
        for size in (0, 63, 64, 127, 128):
            self.assertEqual(context_for_kv_budget(self.report, size), size // 64)
        self.assertEqual(context_for_kv_budget(self.report, 48, 1, 2), 1)

    def test_caps(self):
        self.assertEqual(context_for_kv_budget(self.report, 2**40), 4096)
        self.report["observed"]["qwen2.context_length"] = 512
        self.assertEqual(context_for_kv_budget(self.report, 2**40), 512)

    def test_invalid_budget(self):
        for value in (True, -1, 2**63, 1.5):
            with self.assertRaises(ValueError):
                context_for_kv_budget(self.report, value)
