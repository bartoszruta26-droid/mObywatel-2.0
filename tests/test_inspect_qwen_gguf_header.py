# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import io
import json
import tempfile
from contextlib import redirect_stdout
from pathlib import Path
import struct
import unittest
from scripts.inspect_qwen_gguf_header import inspect_header, inspect_file, main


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

    def test_regular_file_and_cli_receipt(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "fixture.gguf"
            raw = struct.pack("<4sIQQ", b"GGUF", 3, 5, 7) + b"synthetic"
            path.write_bytes(raw)
            output = io.StringIO()
            with redirect_stdout(output):
                self.assertEqual(0, main([str(path)]))
            receipt = json.loads(output.getvalue())
            self.assertEqual({"scope": "FIXED_HEADER_ONLY", "result": "HEADER_OBSERVED",
                              "version": 3, "tensorCount": 5, "metadataCount": 7}, receipt)
            self.assertEqual(raw, path.read_bytes())
            self.assertNotIn(str(path), output.getvalue())

    def test_missing_directory_and_short_file(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            path = root / "short.gguf"
            path.write_bytes(b"GGUF")
            for candidate, result in ((root, "NOT_REGULAR_FILE"),
                                      (root / "missing", "IO_ERROR"),
                                      (path, "TRUNCATED_HEADER")):
                with self.subTest(result=result):
                    self.assertEqual({"result": result}, inspect_file(candidate))
                    output = io.StringIO()
                    with redirect_stdout(output):
                        self.assertEqual(1, main([str(candidate)]))
                    self.assertEqual({"scope": "FIXED_HEADER_ONLY", "result": result},
                                     json.loads(output.getvalue()))

    def test_big_endian_version_not_misreported_as_supported(self):
        raw = struct.pack(">4sIQQ", b"GGUF", 3, 5, 7)
        self.assertEqual({"result": "UNSUPPORTED_HEADER_VERSION"},
                         inspect_header(io.BytesIO(raw)))


if __name__ == "__main__":
    unittest.main()
