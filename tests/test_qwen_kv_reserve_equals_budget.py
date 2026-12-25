# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Synthetic byte reservation: no model, device or actual allocation."""
import unittest

from scripts.plan_qwen_kv import plan_kv


def sample():
    return {"result": "PREFIX_OBSERVED", "stopReason": "ALL_ENTRIES",
            "observed": {"general.architecture": "qwen2", "qwen2.context_length": 100,
                         "qwen2.block_count": 2, "qwen2.embedding_length": 8,
                         "qwen2.attention.head_count": 2}}


class ReserveEqualsBudgetTests(unittest.TestCase):
    def test_entire_budget_reserved_has_no_payload_or_free_bytes(self):
        for budget in (0, 256, 2**63 - 1):
            with self.subTest(budget=budget):
                plan = plan_kv(sample(), budget, reserve_bytes=budget, sequences=2,
                               block_tokens=2, requested_tokens=13)
                self.assertEqual(plan["reservedBytes"], budget)
                self.assertEqual(plan["payloadBytes"], 0)
                self.assertEqual(plan["remainingBytes"], 0)
                self.assertEqual(plan["tokensPerSequence"], 0)
                self.assertEqual(plan["shortfallTokensPerSequence"], 13)
                self.assertEqual(plan["limits"], ["budget"])

    def test_releasing_a_whole_shared_block_restores_only_that_block(self):
        plan = plan_kv(sample(), 1024, reserve_bytes=768, sequences=2,
                       block_tokens=2, requested_tokens=13)
        self.assertEqual((plan["tokensPerSequence"], plan["payloadBytes"]), (2, 256))
        self.assertEqual(plan["remainingBytes"], 0)
        self.assertEqual(plan["reservedBytes"] + plan["payloadBytes"], 1024)

    def test_reserving_one_byte_more_than_the_budget_is_invalid(self):
        for budget in (0, 256):
            with self.subTest(budget=budget):
                with self.assertRaisesRegex(ValueError, "Invalid reserve"):
                    plan_kv(sample(), budget, reserve_bytes=budget + 1)
