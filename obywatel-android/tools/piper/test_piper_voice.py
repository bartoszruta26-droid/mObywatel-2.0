# SPDX-License-Identifier: EUPL-1.2
import io
import json
import math
import struct
import tempfile
import unittest
import wave
import zipfile
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch
import piper_voice as pv


def clip(freq):
    out = io.BytesIO()
    with wave.open(out, "wb") as w:
        w.setparams((1, 2, 16000, 0, "NONE", ""))
        w.writeframes(struct.pack("<16000h", *(int(8000*math.sin(freq*i/16000))
                                               for i in range(16000))))
    return out.getvalue()


class Training(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.archive = self.root / "job.zip"
        with zipfile.ZipFile(self.archive, "w") as z:
            z.writestr("job.json", json.dumps(dict(version=1, quality="HIGH", source="a"*64,
                                                   real=3, prompts=["Dzień dobry."])))
            for i, freq in enumerate([1500, 1500, 0]):
                z.writestr(f"real-{i}.wav", clip(freq))
            z.writestr("synthetic-0.wav", clip(1700))

    def test_prepare(self):
        (self.root/"more.wav").write_bytes(clip(2200))
        (self.root/"more.txt").write_text("Łąka", encoding="utf-8")
        work = self.root/"work"
        with patch.dict("sys.modules", {"faster_whisper": unittest.mock.Mock()}) as modules:
            asr = modules["faster_whisper"].WhisperModel.return_value.transcribe
            asr.return_value = ([SimpleNamespace(text="Próba głosu.")], None)
            pv.prepare(self.archive, work, self.root, self.root)
            asr.assert_called_once()
        report = json.loads((work/"quality.json").read_text())
        self.assertEqual(report["seconds"], dict(real=2, synthetic=1))
        self.assertEqual(report["clips"][1][3], "Duplikat")
        self.assertIn("Cisza", report["clips"][2][3])
        self.assertIn("łąka", (work/"metadata.csv").read_text())

    def test_extra_entry(self):
        with zipfile.ZipFile(self.archive, "a") as z:
            z.writestr("../unexpected", "x")
        with self.assertRaises(ValueError):
            pv.unpack(self.archive, self.root)

    def test_architecture(self):
        for quality, rate in [("LOW",16000), ("MEDIUM",22050), ("HIGH",22050)]:
            cmd = pv.training_args(self.root, quality, 5, 2, "base.ckpt")
            self.assertEqual(cmd[cmd.index("--model.sample_rate")+1], str(rate))
            self.assertEqual("--model.resblock" in cmd, quality=="HIGH")
            self.assertEqual(cmd[-2:], ["--model.warmstart_ckpt", "base.ckpt"])
