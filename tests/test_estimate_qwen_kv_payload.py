# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import unittest

from scripts.estimate_qwen_kv_payload import estimate_kv_payload


def fixture(stop="ALL_ENTRIES"):
    return {"result": "PREFIX_OBSERVED", "stopReason": stop,
            "observed": {"general.architecture": "qwen2",
                         "qwen2.context_length": 32768,
                         "qwen2.block_count": 24,
                         "qwen2.embedding_length": 896,
                         "qwen2.attention.head_count": 14,
                         "qwen2.attention.head_count_kv": 2}}


class KvPayloadTests(unittest.TestCase):
    def test_dense_payload_for_synthetic_dimensions(self):
        report = estimate_kv_payload(fixture(), 2048)
        self.assertEqual(12288, report["bytesPerToken"])
        self.assertEqual(25165824, report["payloadBytes"])
        self.assertEqual("DENSE_KV_PAYLOAD_ARITHMETIC_ONLY", report["scope"])

    def test_explicit_different_key_value_dimensions_and_widths(self):
        data = fixture("ARRAY_NOT_READ")
        data["observed"].update({"qwen2.attention.key_length": 64,
                                 "qwen2.attention.value_length": 32})
        result = estimate_kv_payload(data, 128, key_bytes=2, value_bytes=4)
        self.assertEqual(12288, result["bytesPerToken"])
        self.assertEqual(1572864, result["payloadBytes"])
        self.assertFalse(result["metadataComplete"])

    def test_partial_prefix_never_assumes_missing_dimensions(self):
        for field in ("qwen2.attention.head_count_kv", "qwen2.attention.key_length",
                      "qwen2.attention.value_length"):
            data = fixture("ARRAY_NOT_READ")
            data["observed"].update({"qwen2.attention.key_length": 64,
                                     "qwen2.attention.value_length": 64})
            del data["observed"][field]
            with self.subTest(field=field), self.assertRaises(ValueError):
                estimate_kv_payload(data, 128)

    def test_complete_metadata_can_use_standard_attention_defaults(self):
        data = fixture()
        del data["observed"]["qwen2.attention.head_count_kv"]
        self.assertEqual(86016, estimate_kv_payload(data, 128)["bytesPerToken"])

    def test_invalid_dimensions_are_rejected(self):
        for field, value in (("general.architecture", "OTHER"),
                             ("qwen2.embedding_length", 897),
                             ("qwen2.attention.head_count_kv", 3),
                             ("qwen2.block_count", True),
                             ("qwen2.block_count", 2**64 - 1)):
            data = fixture()
            data["observed"][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                estimate_kv_payload(data, 128)

    def test_context_and_element_width_bounds(self):
        for context, width in ((0, 2), (4097, 2), (True, 2), (128, 0), (128, 5)):
            with self.subTest(context=context, width=width), self.assertRaises(ValueError):
                estimate_kv_payload(fixture(), context, key_bytes=width)
        data = fixture()
        data["observed"]["qwen2.context_length"] = 127
        with self.assertRaises(ValueError):
            estimate_kv_payload(data, 128)


if __name__ == "__main__":
    unittest.main()
