# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise in-directory staging when real filesystem names are near NAME_MAX."""
import os
from pathlib import Path
import tempfile
import unittest

from clean_line_numbers import process_file


@unittest.skipUnless(hasattr(os, "pathconf"), "Filesystem NAME_MAX query unavailable")
class LongStagingNameTests(unittest.TestCase):
    def test_valid_long_source_and_backup_do_not_require_a_long_staging_name(self):
        original = b"1  alpha\n2  beta\n3  gamma\n4  delta\n5  epsilon\n"
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            limit = os.pathconf(root, "PC_NAME_MAX")
            if not 20 <= limit <= 1024:
                self.skipTest("Unusual or unknown filename limit")
            wanted = limit - 5
            for index, stem in enumerate(("a", "ą")):
                with self.subTest(stem=stem):
                    suffix = f"{index}.txt"
                    budget = wanted - len(os.fsencode(suffix))
                    repeat, pad = divmod(budget, len(os.fsencode(stem)))
                    source = root / (stem * repeat + "x" * pad + suffix)
                    backup = source.with_name(source.name + ".bak")
                    self.assertEqual(len(os.fsencode(source.name)), wanted)
                    source.write_bytes(original)
                    before = set(root.iterdir())

                    preview, message = process_file(source)
                    self.assertTrue(preview, message)
                    self.assertEqual(set(root.iterdir()), before)
                    applied, message = process_file(source, dry_run=False)
                    self.assertTrue(applied, message)
                    self.assertEqual(source.read_bytes(), b"alpha\nbeta\ngamma\ndelta\nepsilon\n")
                    self.assertEqual(backup.read_bytes(), original)
                    self.assertEqual(set(root.iterdir()), before | {backup})


if __name__ == "__main__":
    unittest.main()
