# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Offline export with onnxruntime 1.23.2, onnx and numpy.

python multi8_qdq.py decoder.onnx 128 out calibration/*.npz --validation heldout.npz
Use the pinned Multi8Split decoder and independent front.onnx output pairs saved
with np.savez(path, z=latent, voice=conditioning). For debug APKs use run-as
to place both ONNX and .sha256 files in no_backup/multi8-pl-v1/qdq/ and restart the process.
"""
import argparse
import hashlib
from pathlib import Path
import tempfile

import numpy as np

Z = "/Mul_7_output_0"
VOICE = "/Unsqueeze_output_0"


def sample(path, frames):
    with np.load(path, allow_pickle=False) as data:
        z, voice = data["z"], data["voice"]
    for value, shape in ((z, (1, 192, frames)), (voice, (1, 512, 1))):
        if (value.shape != shape or value.dtype != np.float32
                or not np.isfinite(value).all() or not value.any()):
            raise ValueError(f"Invalid calibration tensor in {path}, expected {shape}")
    return {Z: z, VOICE: voice}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("decoder", type=Path)
    parser.add_argument("frames", type=int)
    parser.add_argument("out", type=Path)
    parser.add_argument("calibration", nargs="+", type=Path)
    parser.add_argument("--validation", required=True, type=Path)
    args = parser.parse_args()
    frames = args.frames
    if not 1 <= frames <= 22050 * 90 // 256:
        parser.error("Invalid frame count")
    if any(p.samefile(args.validation) for p in args.calibration):
        parser.error("Use a separate validation sample")
    if hashlib.sha256(args.decoder.read_bytes()).hexdigest() != (
            "00fb2f3b12ba9ed53992e0fe163b783ee747a90ba6ce20b6a3c6337d3ebdba90"):
        parser.error("Unexpected Multi8Split decoder")
    import onnx
    import onnxruntime as ort
    from onnxruntime.quantization import CalibrationDataReader, QuantType, quantize
    from onnxruntime.quantization.execution_providers.qnn import get_qnn_qdq_config

    class Reader(CalibrationDataReader):
        def __init__(self):
            self.rewind()

        def rewind(self):
            self.paths = iter(args.calibration)

        def get_next(self):
            path = next(self.paths, None)
            return None if path is None else sample(path, frames)

    validation = sample(args.validation, frames)
    args.out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=args.out) as tmp:
        src = str(Path(tmp) / "fixed.onnx")
        dst = Path(tmp) / f"decoder-{frames}.onnx"
        model = onnx.load(str(args.decoder))
        for value in [*model.graph.input, *model.graph.output, *model.graph.value_info]:
            for dim in value.type.tensor_type.shape.dim:
                if dim.dim_param in ("frames", "samples"):
                    dim.dim_value = frames if dim.dim_param == "frames" else frames * 256
        onnx.save(onnx.shape_inference.infer_shapes(model), src)
        cfg = get_qnn_qdq_config(src, Reader(), activation_type=QuantType.QUInt8,
                                 weight_type=QuantType.QUInt8)
        quantize(src, str(dst), cfg)
        onnx.checker.check_model(str(dst))
        graph = onnx.load(str(dst), load_external_data=False).graph
        if any(onnx.external_data_helper.uses_external_data(t) for t in graph.initializer):
            raise ValueError("Expected self-contained decoder")
        if not any(n.op_type == "QuantizeLinear" for n in graph.node):
            raise ValueError("Missing quantization nodes")

        def render(path):
            sess = ort.InferenceSession(str(path), providers=["CPUExecutionProvider"])
            pcm = sess.run(None, validation)[0].astype(np.float64).ravel()
            if pcm.size != frames * 256 or not np.isfinite(pcm).all() or not pcm.any():
                raise ValueError("Invalid output")
            return pcm

        ref, audio = render(src), render(dst)
        error = np.linalg.norm(audio - ref) / np.linalg.norm(ref)
        print(f"Relative PCM error {error:.5f}")
        if not np.isfinite(error) or error >= 1:
            raise ValueError("Quantization error exceeds signal")
        digest = hashlib.sha256(dst.read_bytes()).hexdigest()
        manifest = Path(tmp) / (dst.name + ".sha256")
        manifest.write_text(digest, encoding="ascii")
        dst.replace(args.out / dst.name)
        manifest.replace(args.out / manifest.name)


if __name__ == "__main__":
    main()
