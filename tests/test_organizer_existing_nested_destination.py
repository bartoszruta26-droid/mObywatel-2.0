# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""Keep an existing child output directory out of the flat source scan."""

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


class OrganizerNestedDestinationTests(unittest.TestCase):
    def test_existing_child_output_is_not_used_as_a_source(self):
        for aliased in (False, True):
            with self.subTest(aliased=aliased), tempfile.TemporaryDirectory() as work:
                root = Path(work).resolve()
                source = root / "wejście"
                destination = source / "wynik"
                destination.mkdir(parents=True)
                previous = destination / "stare__dalej.txt"
                previous.write_bytes(b"already organized\n")
                incoming = source / "nowe__tekst.txt"
                incoming.write_bytes("Przykładowy wpis\n".encode())
                self.assertNotEqual(source, destination)
                selected = destination
                if aliased:
                    selected = root / "alias folderu"
                    try:
                        selected.symlink_to(destination, target_is_directory=True)
                    except (NotImplementedError, OSError) as exc:
                        self.skipTest(f"directory aliases unavailable: {exc}")

                result = subprocess.run(
                    [sys.executable, str(SCRIPT), str(source), str(selected)],
                    capture_output=True, encoding="utf-8", timeout=10,
                )

                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertIn("Processed: 1; skipped: 1", result.stdout)
                self.assertIn(f"Output: {destination}", result.stdout)
                self.assertEqual(previous.read_bytes(), b"already organized\n")
                self.assertEqual(incoming.read_bytes(), (destination / "nowe" / "tekst.txt").read_bytes())
                self.assertEqual(
                    sorted(str(entry.relative_to(destination)) for entry in destination.rglob("*")),
                    ["nowe", str(Path("nowe") / "tekst.txt"), "stare__dalej.txt"],
                )
