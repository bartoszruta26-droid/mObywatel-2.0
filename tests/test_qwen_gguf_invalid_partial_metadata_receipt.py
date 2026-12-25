# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Only a complete requested observation may underpin a synthetic budget report."""
from contextlib import redirect_stdout
import errno
import io
import json
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata


def field(text):
    raw = text.encode("ascii")
    return struct.pack("<Q", len(raw)) + raw


def entry(key, kind, value):
    return field(key) + struct.pack("<I", kind) + value


def synthetic_prefix():
    rows = [entry("general.architecture", 8, field("qwen2"))]
    for key, value in (("context_length", 2048), ("block_count", 2),
                       ("embedding_length", 64), ("attention.head_count", 4)):
        rows.append(entry("qwen2." + key, 4, struct.pack("<I", value)))
    # All fields required for a useful estimate are already readable. A failing
    # final scalar must nevertheless invalidate this observation, not yield a receipt.
    rows.append(entry("general.note", 8, field("synthetic trailing scalar")))
    return struct.pack("<4sIQQ", b"GGUF", 3, 0, len(rows)) + b"".join(rows)


class MetadataReadBoundary(unittest.TestCase):
    def assert_cli_failure(self, path, result):
        out = io.StringIO()
        with redirect_stdout(out):
            self.assertEqual(metadata.main([str(path), "--kv-budget-bytes", "1024"]), 1)
        self.assertEqual(json.loads(out.getvalue()),
                         {"result": result, "scope": "SCALAR_METADATA_PREFIX_ONLY"})

    def test_partial_tail_and_interrupted_tail_are_distinct_and_never_report_a_budget(self):
        raw = synthetic_prefix()
        failure_offset = len(raw) - len(b"synthetic trailing scalar")
        with tempfile.TemporaryDirectory() as work:
            complete = Path(work) / "complete-fixture.gguf"
            short = Path(work) / "short-fixture.gguf"
            complete.write_bytes(raw)
            short.write_bytes(raw[:-1])

            with patch.object(metadata, "context_for_kv_budget", return_value=0) as estimate:
                self.assert_cli_failure(short, "INVALID_OR_TRUNCATED_METADATA")
                estimate.assert_not_called()

            real_fdopen = metadata.os.fdopen
            opened = []
            touched = []

            class InterruptedTail:
                def __init__(self, stream):
                    self.stream = stream

                def __enter__(self):
                    self.stream.__enter__()
                    return self

                def __exit__(self, *exc):
                    return self.stream.__exit__(*exc)

                def fileno(self):
                    return self.stream.fileno()

                def read(self, size):
                    at = self.stream.tell()
                    if at == failure_offset:
                        touched.append(at)
                        raise OSError(errno.EIO, "synthetic interruption")
                    return self.stream.read(size)

            def open_fixture(*args, **kwargs):
                stream = real_fdopen(*args, **kwargs)
                opened.append(stream)
                return InterruptedTail(stream)

            with patch.object(metadata.os, "fdopen", side_effect=open_fixture), \
                    patch.object(metadata, "context_for_kv_budget", return_value=0) as estimate:
                self.assert_cli_failure(complete, "IO_ERROR")
                estimate.assert_not_called()
            self.assertEqual(touched, [failure_offset])
            self.assertEqual(len(opened), 1)
            self.assertTrue(opened[0].closed)
            self.assertEqual(complete.read_bytes(), raw)

            out = io.StringIO()
            with redirect_stdout(out):
                self.assertEqual(metadata.main([str(complete), "--kv-budget-bytes", "1024"]), 0)
            report = json.loads(out.getvalue())
            self.assertEqual(report["stopReason"], "ALL_ENTRIES")
            self.assertEqual(report["entriesObserved"], 6)
            self.assertEqual(report["kvBudget"]["maxContextTokens"], 2)


if __name__ == "__main__":
    unittest.main()
