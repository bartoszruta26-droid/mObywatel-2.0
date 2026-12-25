# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Check exact unsigned scalar reporting on inert metadata prefixes."""

import io
import struct
import unittest

from scripts import inspect_qwen_gguf_metadata as metadata


def scalar(key, kind, encoded):
    name = key.encode("ascii")
    return struct.pack("<Q", len(name)) + name + struct.pack("<I", kind) + encoded


class GgufUnsignedScalars(unittest.TestCase):
    def test_high_bytes_of_unsigned_values_are_observed_without_touching_the_suffix(self):
        small_key = "qwen2.attention.head_count"
        wide_key = "qwen2.context_length"
        for fields in (
            ((small_key, 4, bytes.fromhex("674523f1"), 0xf1234567),
             (wide_key, 10, bytes.fromhex("efcdab89674523f1"), 0xf123456789abcdef)),
            ((wide_key, 10, bytes.fromhex("0000000001000000"), 2**32),
             (small_key, 4, bytes.fromhex("ffffffff"), 2**32 - 1)),
        ):
            with self.subTest(order=tuple(record[0] for record in fields)):
                prefix = struct.pack("<4sIQQ", b"GGUF", 3, 1, len(fields)) + b"".join(
                    scalar(key, kind, data) for key, kind, data, _ in fields
                )
                stream = io.BytesIO(prefix + b"unread inert suffix")
                result = metadata.inspect_metadata(stream)
                self.assertEqual(result["observed"], {key: value for key, _, _, value in fields})
                self.assertEqual(result["stopReason"], "ALL_ENTRIES")
                self.assertEqual(result["entriesObserved"], len(fields))
                self.assertEqual(result["bytesRead"], len(prefix))
                self.assertEqual(stream.tell(), len(prefix))


if __name__ == "__main__":
    unittest.main()
