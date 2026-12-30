# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Lossless Multi8 decoder interchange. Store graph description and all parameters."""
from pathlib import Path
import tempfile
import json
import hashlib
from collections import Counter
import gguf
import numpy as np
import onnx
from multi8_calibrate import split

with tempfile.TemporaryDirectory() as work:
    split(Path("voice.onnx"), Path(work))
    graph = onnx.load(str(Path(work) / "decoder.onnx")).graph
out = Path("out")
out.mkdir(exist_ok=True)
path = out / "multi8-decoder.gguf"
writer = gguf.GGUFWriter(str(path), "piper-multi8-decoder")
params = {}
nodes = []
for i, tensor in enumerate(graph.initializer):
    name = f"w{i}"
    value = onnx.numpy_helper.to_array(tensor)
    if value.dtype != np.float32:
        raise ValueError((name, value.dtype))
    params[tensor.name] = name
    writer.add_tensor(name, np.ascontiguousarray(value))
for n in graph.node:
    attrs = {}
    for a in n.attribute:
        v = onnx.helper.get_attribute_value(a)
        if isinstance(v, onnx.TensorProto):
            v = onnx.numpy_helper.to_array(v).tolist()
        if isinstance(v, bytes):
            v = v.decode()
        attrs[a.name] = v
    nodes.append([n.op_type, list(n.input), list(n.output), attrs])
print(Counter(n[0] for n in nodes), nodes[:3], nodes[-2:])
metadata = json.dumps(dict(params=params, nodes=nodes), separators=(",", ":"))
writer.add_string("piper.graph", metadata)
writer.write_header_to_file()
writer.write_kv_data_to_file()
writer.write_tensors_to_file()
writer.close()
reader = gguf.GGUFReader(str(path))
data = {t.name: t.data for t in reader.tensors}
if len(data) != len(params):
    raise ValueError("Incomplete GGUF")
for t in graph.initializer:
    if data[params[t.name]].tobytes() != onnx.numpy_helper.to_array(t).tobytes():
        raise ValueError(t.name)
print("GGUF tensors verified", len(data), hashlib.sha256(path.read_bytes()).hexdigest())
