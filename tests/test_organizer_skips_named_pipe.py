# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
"""Named pipes are not copied as text files by the standalone organizer."""

import os
from pathlib import Path
import stat
import subprocess
import sys
import tempfile
import unittest


@unittest.skipUnless(hasattr(os, "mkfifo"), "requires a local named pipe")
class OrganizerNamedPipeTests(unittest.TestCase):
    def test_pipe_is_skipped_before_and_after_a_regular_source_file(self):
        script = Path(__file__).resolve().parents[1] / "organize_files.py"
        with tempfile.TemporaryDirectory() as work:
            for name in ("a__channel.txt", "z__channel.txt"):
                with self.subTest(pipe=name):
                    root = Path(work) / name[0]
                    source, output = root / "input", root / "output"
                    source.mkdir(parents=True)
                    output.mkdir()
                    pipe = source / name
                    os.mkfifo(pipe)
                    inode = pipe.stat().st_ino
                    regular = source / "m__plain.txt"
                    regular.write_bytes(b"Fictional line\r\n")
                    existing = output / "keep.txt"
                    existing.write_bytes(b"Previous output")
                    result = subprocess.run(
                        [sys.executable, str(script), str(source), str(output)],
                        capture_output=True, text=True, timeout=5,
                    )

                    self.assertEqual(result.returncode, 0, result.stderr)
                    self.assertEqual(result.stderr, "")
                    self.assertEqual(result.stdout.splitlines(),
                                     ["Processed: 1; skipped: 1", f"Output: {output}"])
                    self.assertEqual({p.name for p in output.iterdir()}, {"keep.txt", "m"})
                    self.assertEqual(list((output / "m").iterdir()), [output / "m/plain.txt"])
                    self.assertEqual((output / "m/plain.txt").read_bytes(), regular.read_bytes())
                    self.assertEqual(existing.read_bytes(), b"Previous output")
                    self.assertEqual(pipe.stat().st_ino, inode)
                    self.assertTrue(stat.S_ISFIFO(pipe.stat().st_mode))


if __name__ == "__main__":
    unittest.main()
