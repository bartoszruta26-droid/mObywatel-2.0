# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

from errno import EIO
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

from organize_files import organize_files


class OrganizerResolveFailureTests(unittest.TestCase):
    def test_destination_lookup_failure_reports_previous_copy_and_preserves_input(self):
        for error in (OSError(EIO, "synthetic lookup failure"), RuntimeError("synthetic\nresolution failure")):
            with self.subTest(error=type(error).__name__), TemporaryDirectory() as work:
                root = Path(work).resolve()
                source, target = root / "source", root / "target"
                source.mkdir()
                originals = {"a.txt": b"copied", "b__sample.txt": b"original", "c.txt": b"later"}
                for name, payload in originals.items():
                    (source / name).write_bytes(payload)
                resolve = Path.resolve

                def fail_one(path, *args, **kwargs):
                    if path == target / "b" / "sample.txt":
                        raise error
                    return resolve(path, *args, **kwargs)

                with patch.object(Path, "resolve", fail_one):
                    with self.assertRaises(OSError) as caught:
                        organize_files(str(source), str(target))

                self.assertIs(caught.exception.__cause__, error)
                message = str(caught.exception)
                self.assertIn("Could not resolve destination", message)
                self.assertIn("'b__sample.txt'", message)
                self.assertIn("Files fully copied before failure: 1", message)
                self.assertEqual(len(message.splitlines()), 1)
                self.assertEqual({p.name: p.read_bytes() for p in target.iterdir()}, {"a.txt": b"copied"})
                self.assertEqual({p.name: p.read_bytes() for p in source.iterdir()}, originals)
