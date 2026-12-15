# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Synthetic arithmetic checks; this does not measure runtime memory or load a model."""

import unittest
from copy import deepcopy

from scripts.estimate_qwen_kv_payload import estimate_kv_payload


class KvPayloadScalingTest(unittest.TestCase):
    def setUp(self):
        self.fixture = {
            "result": "PREFIX_OBSERVED",
            "stopReason": "ALL_ENTRIES",
            "observed": {
                "general.architecture": "qwen2",
                "qwen2.context_length": 2048,
                "qwen2.block_count": 6,
                "qwen2.embedding_length": 256,
                "qwen2.attention.head_count": 8,
                "qwen2.attention.head_count_kv": 2,
                "qwen2.attention.key_length": 24,
                "qwen2.attention.value_length": 16,
            },
        }

    def test_scaling_one_factor_keeps_other_factors_fixed(self):
        original = deepcopy(self.fixture)
        base = estimate_kv_payload(self.fixture, 20, key_bytes=1, value_bytes=2)
        self.assertEqual(base["bytesPerToken"], 672)
        self.assertEqual(base["payloadBytes"], 13440)
        for field in ("qwen2.block_count", "qwen2.attention.head_count_kv"):
            with self.subTest(field=field):
                changed = deepcopy(self.fixture)
                changed["observed"][field] *= 2
                estimate = estimate_kv_payload(changed, 20, key_bytes=1, value_bytes=2)
                self.assertEqual(estimate["bytesPerToken"], 2 * base["bytesPerToken"])
                self.assertEqual(estimate["payloadBytes"], 2 * base["payloadBytes"])
        more_context = estimate_kv_payload(self.fixture, 40, key_bytes=1, value_bytes=2)
        self.assertEqual(more_context["bytesPerToken"], base["bytesPerToken"])
        self.assertEqual(more_context["payloadBytes"], 2 * base["payloadBytes"])
        self.assertEqual(self.fixture, original)

    def test_asymmetric_width_changes_affect_only_their_own_component(self):
        base = estimate_kv_payload(self.fixture, 20, key_bytes=1, value_bytes=2)
        more_keys = estimate_kv_payload(self.fixture, 20, key_bytes=2, value_bytes=2)
        more_values = estimate_kv_payload(self.fixture, 20, key_bytes=1, value_bytes=3)
        self.assertEqual(more_keys["bytesPerToken"] - base["bytesPerToken"], 288)
        self.assertEqual(more_values["bytesPerToken"] - base["bytesPerToken"], 192)


if __name__ == "__main__":
    unittest.main()
