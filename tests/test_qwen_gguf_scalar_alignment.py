# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Offline alignment checks for ordinary scalar metadata in synthetic GGUF data."""
import io
import struct
import unittest

from scripts import inspect_qwen_gguf_metadata as metadata


SCALARS = (
    (0, "<B", 219), (1, "<b", -73), (2, "<H", 25001), (3, "<h", -1011),
    (4, "<I", 100001), (5, "<i", -100002), (6, "<f", 1.25), (7, "<B", 1),
    (10, "<Q", 2**40 + 3), (11, "<q", -(2**39 + 7)), (12, "<d", -3.125),
)


def entry(key, kind, payload):
    key_bytes = key.encode("ascii")
    return struct.pack("<Q", len(key_bytes)) + key_bytes + struct.pack("<I", kind) + payload


def binary(entries):
    # The synthetic file declares zero tensors; no model weights are needed.
    return struct.pack("<4sIQQ", b"GGUF", 3, 0, len(entries)) + b"".join(entries)


class ScalarAlignmentTests(unittest.TestCase):
    def assert_aligned(self, ignored_entries):
        marker = entry("qwen2.context_length", 4, struct.pack("<I", 4096))
        blob = binary([*ignored_entries, marker])
        stream = io.BytesIO(blob + b"unread suffix")
        result = metadata.inspect_metadata(stream)
        self.assertEqual("PREFIX_OBSERVED", result["result"])
        self.assertEqual("ALL_ENTRIES", result["stopReason"])
        self.assertEqual(len(ignored_entries) + 1, result["entriesObserved"])
        self.assertEqual({"qwen2.context_length": 4096}, result["observed"])
        self.assertEqual(len(blob), result["bytesRead"])
        self.assertEqual(b"unread suffix", stream.read())

    def test_each_scalar_leaves_the_following_key_aligned(self):
        for kind, fmt, value in SCALARS:
            with self.subTest(kind=kind):
                self.assert_aligned([entry("fixture.scalar", kind, struct.pack(fmt, value))])

    def test_mixed_scalars_keep_the_final_key_aligned(self):
        self.assert_aligned([entry(f"fixture.scalar_{kind}", kind, struct.pack(fmt, value))
                             for kind, fmt, value in SCALARS])


if __name__ == "__main__":
    unittest.main()
