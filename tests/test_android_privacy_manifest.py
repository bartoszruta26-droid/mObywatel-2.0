# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Static regression checks for private-data OS backup policy."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1] / "obywatel-android/app/src/main"
ANDROID = "{http://schemas.android.com/apk/res/android}"
DOMAINS = {
    "root", "file", "database", "sharedpref", "external",
    "device_root", "device_file", "device_database", "device_sharedpref",
}


class AndroidPrivacyManifestTest(unittest.TestCase):
    def test_manifest_disables_backup_and_references_exclusions(self):
        app = ET.parse(ROOT / "AndroidManifest.xml").getroot().find("application")
        self.assertIsNotNone(app)
        self.assertEqual(app.get(ANDROID + "allowBackup"), "false")
        self.assertEqual(app.get(ANDROID + "dataExtractionRules"),
                         "@xml/private_data_extraction_rules")

    def test_cloud_and_device_transfer_exclude_all_storage_domains(self):
        root = ET.parse(ROOT / "res/xml/private_data_extraction_rules.xml").getroot()
        self.assertEqual(root.tag, "data-extraction-rules")
        for mode in ("cloud-backup", "device-transfer"):
            with self.subTest(mode=mode):
                section = root.find(mode)
                self.assertIsNotNone(section)
                self.assertEqual(section.findall("include"), [])
                self.assertEqual(
                    {(node.get("domain"), node.get("path"))
                     for node in section.findall("exclude")},
                    {(domain, ".") for domain in DOMAINS},
                )


if __name__ == "__main__":
    unittest.main()
