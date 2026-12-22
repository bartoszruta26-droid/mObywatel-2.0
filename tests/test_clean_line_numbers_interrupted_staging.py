# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
"""Interrupted staging preserves the source and does not leave a partial file."""

import os
import shutil
import tempfile
import unittest
from contextlib import contextmanager, nullcontext
from pathlib import Path
from unittest.mock import patch

from clean_line_numbers import process_file


class InterruptedStagingTests(unittest.TestCase):
    def test_interruption_removes_only_the_staging_file(self):
        original = b"1  alpha\r\n2  beta\r\n3  gamma\r\n4  delta\r\n5  epsilon\r\n"
        real_fdopen = os.fdopen
        real_copystat = shutil.copystat

        class InterruptedWriter:
            def __init__(self, stream):
                self.stream = stream

            def write(self, text):
                self.stream.write(text[:3])
                self.stream.flush()
                if os.fstat(self.stream.fileno()).st_size != 3:
                    raise AssertionError("Expected three bytes on disk before interruption")
                raise KeyboardInterrupt

        @contextmanager
        def interrupted_stream(fd, *args, **kwargs):
            with real_fdopen(fd, *args, **kwargs) as stream:
                yield InterruptedWriter(stream)

        for stage in ("write", "metadata"):
            with self.subTest(stage=stage), tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                source = root / "fixture.txt"
                backup = root / "fixture.txt.bak"
                sibling = root / "unrelated-tmp.txt"
                source.write_bytes(original)
                sibling.write_bytes(b"unchanged")

                def interrupted_metadata(old_path, new_path, **kwargs):
                    if Path(new_path) == backup:
                        return real_copystat(old_path, new_path, **kwargs)
                    self.assertTrue(Path(new_path).is_file())
                    raise KeyboardInterrupt

                writer = patch("clean_line_numbers.os.fdopen", new=interrupted_stream)
                metadata = patch("clean_line_numbers.shutil.copystat", side_effect=interrupted_metadata)
                with writer if stage == "write" else nullcontext():
                    with metadata if stage == "metadata" else nullcontext():
                        with patch("clean_line_numbers.os.replace") as replace:
                            with self.assertRaises(KeyboardInterrupt):
                                process_file(source, dry_run=False)
                replace.assert_not_called()
                self.assertEqual(source.read_bytes(), original)
                self.assertEqual(backup.read_bytes(), original)
                self.assertEqual(sibling.read_bytes(), b"unchanged")
                self.assertEqual(set(root.iterdir()), {source, backup, sibling})
