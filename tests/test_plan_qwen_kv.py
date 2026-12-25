# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import unittest

from scripts.plan_qwen_kv import plan_kv


def sample():
    return {"result": "PREFIX_OBSERVED", "stopReason": "ALL_ENTRIES",
            "observed": {"general.architecture": "qwen2", "qwen2.context_length": 100,
                         "qwen2.block_count": 2, "qwen2.embedding_length": 8,
                         "qwen2.attention.head_count": 2}}


class PlanTests(unittest.TestCase):
    def test_exact_and_short(self):
        for budget in (0, 63, 64, 65, 6401):
            plan = plan_kv(sample(), budget)
            self.assertEqual(plan["tokensPerSequence"], min(100, budget // 64))
            self.assertEqual(plan["remainingBytes"] + plan["payloadBytes"], budget)

    def test_reserve(self):
        self.assertEqual(plan_kv(sample(), 128, reserve_bytes=65)["payloadBytes"], 0)
        for invalid in (-1, True, 129, 1.5):
            with self.assertRaises(ValueError):
                plan_kv(sample(), 128, reserve_bytes=invalid)

    def test_sequences(self):
        plan = plan_kv(sample(), 383, sequences=3)
        self.assertEqual((plan["tokensPerSequence"], plan["payloadBytes"]), (1, 192))
        for invalid in (False, 0, -1, 2.5):
            with self.assertRaises(ValueError):
                plan_kv(sample(), 383, sequences=invalid)

    def test_sequence_count_is_not_coerced_to_an_integer(self):
        class IntLike(int):
            pass

        # In particular, True compares equal to 1 and passes the positive
        # lower bound unless the field requires a plain integer.
        for invalid in (True, "1", 1.0, IntLike(1)):
            with self.subTest(sequence_type=type(invalid).__name__):
                with self.assertRaisesRegex(ValueError, "Invalid sequence count"):
                    plan_kv(sample(), 128, sequences=invalid)

        one = plan_kv(sample(), 128, sequences=1)
        two = plan_kv(sample(), 128, sequences=2)
        self.assertEqual((one["tokensPerSequence"], two["tokensPerSequence"]), (2, 1))
        self.assertEqual((one["payloadBytes"], two["payloadBytes"]), (128, 128))

    def test_ceiling(self):
        for requested, expected in ((7, 7), (150, 100)):
            plan = plan_kv(sample(), 65536, requested_tokens=requested)
            self.assertEqual(plan["tokensPerSequence"], expected)
            self.assertEqual(plan["shortfallTokensPerSequence"], requested - expected)
        with self.assertRaises(ValueError):
            plan_kv(sample(), 64, requested_tokens=True)

    def test_blocks(self):
        for budget, expected in ((1023, 0), (1024, 8), (2048, 8)):
            plan = plan_kv(sample(), budget, sequences=2, block_tokens=8, requested_tokens=15)
            self.assertEqual(plan["tokensPerSequence"], expected)
        with self.assertRaises(ValueError):
            plan_kv(sample(), 128, block_tokens=0)

    def test_widths_and_incomplete_metadata(self):
        plan = plan_kv(sample(), 96, key_bytes=1, value_bytes=2)
        self.assertEqual((plan["bytesPerToken"], plan["tokensPerSequence"]), (48, 2))
        prefix = sample()
        prefix["stopReason"] = "BYTE_LIMIT"
        with self.assertRaises(ValueError):
            plan_kv(prefix, 100)

    def test_reference_parity(self):
        from scripts.estimate_qwen_kv_payload import context_for_kv_budget
        for maximum in (100, 8192):
            report = sample()
            report["observed"]["qwen2.context_length"] = maximum
            for budget in (0, 1, 63, 64, 8192, 2**63 - 1):
                self.assertEqual(plan_kv(report, budget)["tokensPerSequence"],
                                 context_for_kv_budget(report, budget))
        for invalid in (-1, True, 2**63):
            with self.assertRaises(ValueError):
                plan_kv(sample(), invalid)

    def test_maximal_uniform_allocation(self):
        for count in (1, 2, 5):
            for block in (1, 8, 32):
                for budget in range(17, 20000, 127):
                    plan = plan_kv(sample(), budget, sequences=count, block_tokens=block,
                                   reserve_bytes=17, requested_tokens=95)
                    n = plan["tokensPerSequence"]
                    self.assertEqual(n % block, 0)
                    self.assertLessEqual(n, 95)
                    self.assertLessEqual(n * 64 * count + 17, budget)
                    self.assertTrue(n + block > 95 or (n + block) * 64 * count + 17 > budget)
        self.assertEqual(plan_kv(sample(), 6400, block_tokens=8)["limits"],
                         ["model", "budget", "block"])

    def test_all_ceiling_reasons_and_block_rounding_are_reported_separately(self):
        report = sample()
        report["observed"]["qwen2.context_length"] = 4096
        sequences = 3
        reserved = 17
        stride = 192
        for usable, block, expected, reasons, remaining in (
            (4096 * stride, 16, 4096, ["planner", "model", "request", "budget"], 0),
            (4096 * stride + 1, 16, 4096, ["planner", "model", "request", "budget"], 1),
            (4096 * stride - 1, 16, 4080, ["budget", "block"], 16 * stride - 1),
            (4097 * stride, 1000, 4000, ["planner", "model", "request", "block"], 97 * stride),
        ):
            with self.subTest(usable=usable, block=block):
                plan = plan_kv(report, usable + reserved, reserve_bytes=reserved,
                               sequences=sequences, requested_tokens=4096, block_tokens=block)
                self.assertEqual(plan["limits"], reasons)
                self.assertEqual(plan["tokensPerSequence"], expected)
                self.assertEqual(plan["shortfallTokensPerSequence"], 4096 - expected)
                self.assertEqual(plan["payloadBytes"], expected * stride)
                self.assertEqual(plan["reservedBytes"], reserved)
                self.assertEqual(plan["remainingBytes"], remaining)
