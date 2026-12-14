# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import io
import struct
import unittest
from scripts.inspect_qwen_gguf_header import inspect_header


class InspectGgufHeaderTest(unittest.TestCase):
    def test_reads_only_fixed_header(self):
        for version in (2, 3):
            stream = io.BytesIO(struct.pack("<4sIQQ", b"GGUF", version, 23, 12) + b"tail")
            self.assertEqual({"result": "HEADER_OBSERVED", "version": version,
                              "tensorCount": 23, "metadataCount": 12}, inspect_header(stream))
            self.assertEqual(24, stream.tell())

    def test_truncated_header(self):
        for size in range(24):
            self.assertEqual({"result": "TRUNCATED_HEADER"}, inspect_header(io.BytesIO(b"x" * size)))

    def test_bad_magic_and_unsupported_version(self):
        for magic, version, expected in ((b"NOPE", 3, "INVALID_MAGIC"),
                                          (b"GGUF", 1, "UNSUPPORTED_HEADER_VERSION"),
                                          (b"GGUF", 4, "UNSUPPORTED_HEADER_VERSION")):
            with self.subTest(version=version, magic=magic):
                self.assertEqual({"result": expected},
                                 inspect_header(io.BytesIO(struct.pack("<4sIQQ", magic, version, 1, 1))))

    def test_counts_are_observations_not_allocations(self):
        raw = struct.pack("<4sIQQ", b"GGUF", 3, 2**64 - 1, 0)
        self.assertEqual(2**64 - 1, inspect_header(io.BytesIO(raw))["tensorCount"])


if __name__ == "__main__":
    unittest.main()
