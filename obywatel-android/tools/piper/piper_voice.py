# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Local training companion for the Polish Android reader."""
import argparse
import array
import csv
import hashlib
import json
import math
from pathlib import Path
import re
import subprocess
import sys
import unicodedata
import wave
import zipfile

RATES = {"LOW": 16000, "MEDIUM": 22050, "HIGH": 22050}
HIGH = {
    "resblock": "1", "resblock_kernel_sizes": "(3,7,11)",
    "resblock_dilation_sizes": "((1,3,5),(1,3,5),(1,3,5))",
    "upsample_rates": "(8,8,2,2)", "upsample_initial_channel": "512",
    "upsample_kernel_sizes": "(16,16,4,4)",
}
LETTERS = "abcdefghijklmnopqrstuvwxyząćęłńóśźż !'(),-.:;?"
DIALECT = set(unicodedata.normalize("NFD", LETTERS))


def write_json(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2), encoding="utf-8")


def clean(text):
    text = unicodedata.normalize("NFC", text.lower()).replace("–", "-").replace("—", "-")
    text = " ".join(text.split())
    if not any(ch.isalpha() for ch in text) or len(text) > 400 or any(ch not in LETTERS for ch in text):
        raise ValueError("Popraw zapis słowny, znaki lub długość tekstu")
    return text


def validate_audio(path, rate):
    with wave.open(str(path), "rb") as f:
        n = f.getnframes()
        if (f.getnchannels(), f.getsampwidth(), f.getframerate()) != (1, 2, rate):
            raise ValueError("Oczekiwano PCM16 mono")
        if not rate // 2 <= n <= rate * 21:
            raise ValueError("Długość poza zakresem 0,5–21 s")
        samples = array.array("h", f.readframes(n))
        if sys.byteorder != "little":
            samples.byteswap()
        if len(samples) != n:
            raise ValueError("Niepełne nagranie")
        mean = sum(samples) / n
        rms = math.sqrt(sum((v - mean)**2 for v in samples) / n)
        if rms < 100 or sum(abs(v) > 32700 for v in samples) > n * 0.01:
            raise ValueError("Cisza, słaby sygnał lub przesterowanie")
        return n / rate, hashlib.sha256(samples.tobytes()).hexdigest()


def unpack(archive, raw):
    with zipfile.ZipFile(archive) as z:
        if len(z.infolist()) > 121 or z.getinfo("job.json").file_size > 100000:
            raise ValueError("Za duży pakiet")
        job = json.loads(z.read("job.json"))
        prompts = job["prompts"]
        if not (job["version"] == 1 and job["quality"] in RATES and
                re.fullmatch("[a-f0-9]{64}", job["source"]) and
                isinstance(prompts, list) and len(prompts) <= 100 and
                all(isinstance(t, str) and len(t) <= 100 for t in prompts) and
                isinstance(job["real"], int) and 1 <= job["real"] <= 20):
            raise ValueError("Błędny opis zadania")
        items = {f"real-{i}.wav": "" for i in range(job["real"])}
        items.update({f"synthetic-{i}.wav": t for i, t in enumerate(prompts)})
        if sorted(z.namelist()) != sorted([*items, "job.json"]):
            raise ValueError("Nieoczekiwane, powtórzone lub brakujące pliki")
        for name in items:
            if z.getinfo(name).file_size > 4500000:
                raise ValueError("Za duży WAV")
            (raw / name).write_bytes(z.read(name))
    return job, items


def prepare(archive, work, extra, asr):
    work.mkdir(parents=True, exist_ok=False)
    raw, audio = work / "raw", work / "audio"
    raw.mkdir()
    audio.mkdir()
    job, items = unpack(archive, raw)
    sources = [(raw / name, label) for name, label in items.items()]
    if extra:
        for path in sorted(extra.glob("*.wav")):
            txt = path.with_suffix(".txt")
            sources.append((path, txt.read_text(encoding="utf-8") if txt.exists() else ""))
    rate = RATES[job["quality"]]
    seen, rows, report = set(), [], []
    recognizer = None
    totals = {"real": 0.0, "synthetic": 0.0}
    for i, (path, label) in enumerate(sources):
        kind = "synthetic" if path.parent == raw and path.name.startswith("synthetic-") else "real"
        dest = audio / f"{kind}-{i:06}.wav"
        try:
            subprocess.run(["ffmpeg", "-v", "error", "-nostdin", "-protocol_whitelist", "file",
                            "-f", "wav", "-i", str(path), "-t", "22", "-ac", "1",
                            "-ar", str(rate), "-c:a", "pcm_s16le", str(dest)], check=True)
            seconds, digest = validate_audio(dest, rate)
            if digest in seen:
                raise ValueError("Duplikat")
            if not label.strip():
                if recognizer is None:
                    from faster_whisper import WhisperModel
                    recognizer = WhisperModel(str(asr), device="cpu", compute_type="int8",
                                              local_files_only=True)
                segments, _ = recognizer.transcribe(str(dest), language="pl", vad_filter=True)
                label = " ".join(s.text.strip() for s in segments)
            text = clean(label)
            rows.append((dest.name, text))
            seen.add(digest)
            totals[kind] += seconds
            report.append([path.name, dest.name, seconds, "OK"])
        except (wave.Error, ValueError, subprocess.CalledProcessError) as error:
            report.append([path.name, dest.name, 0, str(error), label])
    with (work / "metadata.csv").open("w", encoding="utf-8", newline="") as out:
        csv.writer(out, delimiter="|", lineterminator="\n").writerows(rows)
    write_json(work / "job.json", job)
    write_json(work / "quality.json", {"seconds": totals, "clips": report})
    print("Zaakceptowane nagrania:", len(rows), "Sekundy:", totals)
    if not totals["real"]:
        raise ValueError("Brak poprawnych nagrań rzeczywistych")


def training_args(work, quality, epochs, batch, checkpoint):
    cmd = [sys.executable, "-m", "piper_tts.train", "fit",
           "--data.voice_name", "pl_PL-reader-" + quality.lower(),
           "--data.csv_path", str(work / "metadata.csv"), "--data.audio_dir", str(work / "audio"),
           "--data.cache_dir", str(work / "cache"), "--data.config_path", str(work / "config.json"),
           "--data.phoneme_type", "text", "--data.phonemes_path", str(work / "alphabet.json"),
           "--data.espeak_voice", "pl", "--data.batch_size", str(batch),
           "--data.num_test_examples", "0", "--model.sample_rate", str(RATES[quality]),
           "--trainer.default_root_dir", str(work), "--trainer.max_epochs", str(epochs),
           "--trainer.devices", "1", "--trainer.accelerator", "auto"]
    if quality == "HIGH":
        for name, value in HIGH.items():
            cmd.extend(["--model." + name, value])
    if checkpoint:
        cmd.extend(["--model.warmstart_ckpt", str(checkpoint)])
    return cmd


def train(work, checkpoint, epochs, batch):
    from piper_tts.phoneme_ids import DEFAULT_PHONEME_ID_MAP
    job = json.loads((work / "job.json").read_text(encoding="utf-8"))
    quality = job["quality"]
    alphabet = dict(DEFAULT_PHONEME_ID_MAP)
    for symbol in sorted(DIALECT - alphabet.keys()):
        alphabet[symbol] = [1 + max(max(v) for v in alphabet.values())]
    if max(max(v) for v in alphabet.values()) >= 256:
        raise ValueError("Mapa wykracza poza 256 symboli")
    write_json(work / "alphabet.json", alphabet)
    with (work / "metadata.csv").open(encoding="utf-8") as f:
        rows = list(csv.reader(f, delimiter="|"))
    if len(rows) < 10 or not 1 <= batch <= len(rows) * 9 // 10 or epochs < 1:
        raise ValueError("Potrzeba co najmniej 10 fraz, dodatniej liczby epok i partii mieszczącej się w zbiorze")
    for name, label in rows:
        if not re.fullmatch(r"(real|synthetic)-[0-9]+\.wav", name) or label != clean(label):
            raise ValueError("Popraw metadata.csv: " + name)
        validate_audio(work / "audio" / name, RATES[quality])
    if (work / "cache").exists() or (work / "lightning_logs").exists():
        raise ValueError("Użyj świeżego zbioru roboczego, aby nie pomieszać treningów")
    subprocess.run(training_args(work, quality, epochs, batch, checkpoint), check=True, cwd=work)
    last = max(work.rglob("last.ckpt"), key=lambda p: p.stat().st_mtime)
    export(work, last)


def export(work, checkpoint):
    import onnx
    job = json.loads((work / "job.json").read_text(encoding="utf-8"))
    config = json.loads((work / "config.json").read_text(encoding="utf-8"))
    quality = job["quality"]
    if (config["audio"]["sample_rate"] != RATES[quality] or config["phoneme_type"] != "text"
            or config["num_speakers"] != 1 or DIALECT - config["phoneme_id_map"].keys()):
        raise ValueError("Niezgodna konfiguracja Pipera")
    config.update(reader_quality=quality, reader_source=job["source"])
    model = work / "voice.onnx"
    subprocess.run([sys.executable, "-m", "piper_tts.train.export_onnx", "--checkpoint",
                    str(checkpoint), "--output-file", str(model)], check=True, cwd=work)
    onnx.checker.check_model(str(model))
    if model.stat().st_size > 320000000:
        raise ValueError("Model przekracza limit instalatora")
    config_file = work / "voice.onnx.json"
    write_json(config_file, config)
    result = work / ("piper-" + quality.lower() + ".zip")
    with zipfile.ZipFile(result, "w", zipfile.ZIP_DEFLATED) as z:
        for f in (model, config_file):
            z.write(f, f.name)
    print("Pakiet do instalacji:", result)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("step", choices=["prepare", "train", "export"])
    parser.add_argument("work", type=Path)
    parser.add_argument("--archive", type=Path)
    parser.add_argument("--extra", type=Path)
    parser.add_argument("--asr", type=Path)
    parser.add_argument("--checkpoint", type=Path)
    parser.add_argument("--epochs", type=int, default=2000)
    parser.add_argument("--batch", type=int, default=4)
    args = parser.parse_args()
    work = args.work.resolve()
    ckpt = args.checkpoint.resolve(strict=True) if args.checkpoint else None
    if args.step == "prepare":
        if not args.archive or not args.asr or not args.asr.is_dir():
            parser.error("Podaj --archive i --asr z lokalnym modelem Whisper CTranslate2")
        prepare(args.archive, work, args.extra, args.asr)
    elif args.step == "train":
        train(work, ckpt, args.epochs, args.batch)
    elif ckpt:
        export(work, ckpt)
    else:
        parser.error("Podaj --checkpoint")
