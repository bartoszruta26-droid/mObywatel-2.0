# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""An existing Unicode destination stops a batch without changing binary data."""

from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


class OrganizerUnicodeBinaryCollisionTests(unittest.TestCase):
    def test_existing_binary_file_survives_collision_after_one_copy(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / "wejście"
            target = root / "wyjście"
            source.mkdir()
            group = target / "Łódź"
            group.mkdir(parents=True)
            data = {
                "a.bin": bytes(range(256)),
                "b.bin": b"\x00\x80\xffnowy",
                "c.bin": b"\xfe\x00kolejny",
            }
            for name, payload in data.items():
                (source / f"Łódź__{name}").write_bytes(payload)
            old = b"\xff\r\n\x00istniejacy"
            (group / "b.bin").write_bytes(old)

            result = subprocess.run(
                [sys.executable, "-X", "utf8", str(SCRIPT), source.name, target.name],
                cwd=root, capture_output=True, encoding="utf-8", check=False,
            )

            self.assertEqual(result.returncode, 1)
            self.assertEqual(result.stdout, "")
            self.assertIn(str(group / "b.bin"), result.stderr)
            self.assertIn("Files fully copied before failure: 1.", result.stderr)
            self.assertEqual((group / "a.bin").read_bytes(), data["a.bin"])
            self.assertEqual((group / "b.bin").read_bytes(), old)
            self.assertFalse((group / "c.bin").exists())
            for name, payload in data.items():
                self.assertEqual((source / f"Łódź__{name}").read_bytes(), payload)
