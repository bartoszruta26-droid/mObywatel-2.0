# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise the fixed GGUF header receipt with independent large counters."""

from contextlib import redirect_stdout
import io
import json
from pathlib import Path
import struct
import tempfile
import unittest

from scripts.inspect_qwen_gguf_header import main


class GgufHeaderReceiptCounterTest(unittest.TestCase):
    def test_receipt_keeps_both_unsigned_counters_exact(self):
        cases = (
            (2, 2**64 - 17, 2**64 - 1),
            (3, 2**32 + 19, 2**53 + 1),
        )
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "synthetic.gguf"
            for version, tensors, metadata in cases:
                with self.subTest(version=version):
                    header = struct.pack("<4sIQQ", b"GGUF", version, tensors, metadata)
                    path.write_bytes(header)
                    output = io.StringIO()
                    with redirect_stdout(output):
                        self.assertEqual(main([str(path)]), 0)
                    receipt = json.loads(output.getvalue())
                    self.assertEqual(receipt, {
                        "scope": "FIXED_HEADER_ONLY",
                        "result": "HEADER_OBSERVED",
                        "version": version,
                        "tensorCount": tensors,
                        "metadataCount": metadata,
                    })
                    self.assertIs(type(receipt["tensorCount"]), int)
                    self.assertIs(type(receipt["metadataCount"]), int)
                    self.assertEqual(path.read_bytes(), header)


if __name__ == "__main__":
    unittest.main()
