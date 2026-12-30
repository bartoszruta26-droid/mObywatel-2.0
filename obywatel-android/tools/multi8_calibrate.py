# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Run with espeak-ng, numpy, onnx and onnxruntime 1.23.2 installed.
python multi8_calibrate.py voice.onnx voice.onnx.json 128 out
Only stock voices and fixed Polish phrases are used. No private recordings.
"""
import argparse
import os
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import numpy as np

RECIPES = {"front":["080812077079746f7263681a05322e302e313ad7d6a821",[23,889900,926761,25372970,84667082,43609511],"622c0a0f2f4d756c5f375f6f75747075745f3012190a17080112130a0208010a0308c0010a0812066672616d6573622a0a132f556e73717565657a655f6f75747075745f3012130a110801120d0a0208010a030880040a0208014202100f"],"decoder":["080812077079746f7263681a05322e302e313aebdbec1b",[889923,36849,26299731,58367351],"5a2c0a0f2f4d756c5f375f6f75747075745f3012190a17080112130a0208010a0308c0010a0812066672616d65735a2a0a132f556e73717565657a655f6f75747075745f3012130a110801120d0a0208010a030880040a02080162270a066f7574707574121d0a1b080112170a0208010a0208010a0208010a09120773616d706c65734202100f"]}
HASHES = {"front": "089345121d8d5cf611f1772b64cdef64609fef3293fc00e7be67cad8ebaf608c",
          "decoder": "00fb2f3b12ba9ed53992e0fe163b783ee747a90ba6ce20b6a3c6337d3ebdba90"}
TEXTS = (
    "Wczesnym rankiem przechodziliśmy przez most i słyszeliśmy śpiew ptaków.",
    "Czy w przyszłym tygodniu pociąg do Szczecina odjedzie z trzeciego peronu?",
    "Źródło światła przesunęło się powoli wzdłuż ściany, aż zniknęło za drzwiami.",
    "Na końcu ścieżki stał niewielki dom otoczony kwitnącymi jabłoniami.",
)


def split(source, directory):
    if hashlib.sha256(source.read_bytes()).hexdigest() != (
            "2221920b0d7b2d0730eb2d28ab1c3374ef84321b18c4cf2b54420076add02eb4"):
        raise ValueError("Unexpected Multi8 model")
    with source.open("rb") as stream:
        for name, (head, spans, tail) in RECIPES.items():
            dest = directory / (name + ".onnx")
            with dest.open("wb") as out:
                out.write(bytes.fromhex(head))
                for start, count in zip(spans[::2], spans[1::2]):
                    stream.seek(start)
                    out.write(stream.read(count))
                out.write(bytes.fromhex(tail))
            if hashlib.sha256(dest.read_bytes()).hexdigest() != HASHES[name]:
                raise ValueError("Invalid split " + name)


def encode(text, alphabet):
    ipa = subprocess.check_output(["espeak-ng", "-q", "--ipa=1", "-v", "pl", text],
                                  encoding="utf-8").strip().replace("_", "")
    ids = list(alphabet["^"])
    for char in ipa:
        if char in alphabet:
            ids.extend(alphabet[char])
            ids.extend(alphabet["_"])
    if len(ids) < len(text):
        raise ValueError("Check Polish phoneme alphabet")
    return ids + alphabet["$"]


def capture(session, ids, sid, frames, path):
    z, voice = session.run(["/Mul_7_output_0", "/Unsqueeze_output_0"], {
        "input": np.array([ids], np.int64), "input_lengths": np.array([len(ids)], np.int64),
        "sid": np.array([sid], np.int64), "scales": np.array([0.3, 1., 0.3], np.float32)})
    if z.shape[-1] < frames:
        raise ValueError("Sentence too short for requested decoder")
    offset = (z.shape[-1] - frames) * sid // 7
    np.savez(path, z=z[:, :, offset:offset+frames], voice=voice)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("model", type=Path)
    parser.add_argument("config", type=Path)
    parser.add_argument("frames", type=int)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    if not 1 <= args.frames <= 22050 * 90 // 256:
        parser.error("Invalid frame count")
    import onnxruntime as ort
    alphabet = json.loads(args.config.read_text(encoding="utf-8"))["phoneme_id_map"]
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        split(args.model, root)
        front = ort.InferenceSession(str(root / "front.onnx"), providers=["CPUExecutionProvider"])
        samples = []
        for i, text in enumerate(TEXTS):
            ids = encode(text, alphabet)
            for sid in (range(8) if i < len(TEXTS)-1 else [4]):
                path = root / f"{i}-{sid}.npz"
                capture(front, ids, sid, args.frames, path)
                samples.append(path)
        del front
        if os.getenv("MULTI8_NATIVE"):
            ref = ort.InferenceSession(str(root / "decoder.onnx"), providers=["CPUExecutionProvider"])
            from multi8_qdq import sample, Z, VOICE
            for n in (0, 7, -1):
                pair = sample(samples[n], args.frames)
                expected = ref.run(None, pair)[0].ravel()
                raw = root / "input.bin"
                raw.write_bytes(pair[Z].tobytes() + pair[VOICE].tobytes())
                pcm = subprocess.check_output([os.environ["MULTI8_NATIVE"],
                    args.out / "multi8-decoder.gguf", str(args.frames), raw])
                actual = np.frombuffer(pcm, np.float32)
                error = np.linalg.norm(actual - expected) / np.linalg.norm(expected)
                print("Native relative error", n, error, flush=True)
                if not np.isfinite(error) or error > 0.001:
                    raise ValueError("Native output mismatch")
            if os.getenv("MULTI8_VK"):
                # Small dynamic shape for the software Vulkan driver in CI.
                pair[Z] = np.ascontiguousarray(pair[Z][:, :, :16])
                raw.write_bytes(pair[Z].tobytes() + pair[VOICE].tobytes())
                expected = ref.run(None, pair)[0].ravel()
                pcm = subprocess.check_output([os.environ["MULTI8_VK"],
                    args.out / "multi8-decoder.gguf", "16", raw])
                error = np.linalg.norm(np.frombuffer(pcm, np.float32)-expected)/np.linalg.norm(expected)
                print("Vulkan relative error", error, flush=True)
                if not np.isfinite(error) or error > 0.001:
                    raise ValueError("Vulkan output mismatch")
            del ref
        subprocess.run([sys.executable, Path(__file__).with_name("multi8_qdq.py"),
                        root / "decoder.onnx", str(args.frames), args.out,
                        *samples[:-1], "--validation", samples[-1]], check=True)


if __name__ == "__main__":
    main()
