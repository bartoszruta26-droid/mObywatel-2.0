# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""An estimate from an incomplete metadata scan stays marked incomplete."""

import unittest
from scripts.estimate_qwen_kv_payload import estimate_kv_payload


class PartialStopReceiptTests(unittest.TestCase):
    def report(self, reason):
        return {"result": "PREFIX_OBSERVED", "stopReason": reason, "observed": {
            "general.architecture": "qwen2",
            "qwen2.context_length": 6000,
            "qwen2.block_count": 3,
            "qwen2.embedding_length": 32,
            "qwen2.attention.head_count": 8,
            "qwen2.attention.head_count_kv": 2,
            "qwen2.attention.key_length": 4,
            "qwen2.attention.value_length": 2,
        }}

    def test_explicit_dimensions_allow_arithmetic_without_claiming_a_complete_scan(self):
        for reason in ("BYTE_LIMIT", "ENTRY_LIMIT", "STRING_LIMIT", "KEY_LIMIT"):
            with self.subTest(reason=reason):
                result = estimate_kv_payload(self.report(reason), 100, key_bytes=1, value_bytes=2)
                self.assertEqual(result["bytesPerToken"], 48)
                self.assertEqual(result["payloadBytes"], 4800)
                self.assertIs(result["metadataComplete"], False)
                self.assertEqual(result["scope"], "DENSE_KV_PAYLOAD_ARITHMETIC_ONLY")

    def test_incomplete_scan_cannot_use_implicit_dimensions(self):
        for reason in ("BYTE_LIMIT", "ENTRY_LIMIT", "STRING_LIMIT", "KEY_LIMIT"):
            with self.subTest(reason=reason):
                report = self.report(reason)
                del report["observed"]["qwen2.attention.value_length"]
                with self.assertRaisesRegex(ValueError, "Invalid dimension"):
                    estimate_kv_payload(report, 100, key_bytes=1, value_bytes=2)
