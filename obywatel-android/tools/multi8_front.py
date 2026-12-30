# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
from multi8_calibrate import *
import gguf
import onnx
import onnxruntime as ort

split(Path("voice.onnx"), Path("."))
graph = onnx.load("front.onnx").graph
writer = gguf.GGUFWriter("front.gguf", "piper-multi8-front")
params = {}
nodes = []
for i, t in enumerate(graph.initializer):
    name = f"p{i}"
    params[t.name] = [name, list(t.dims)]
    writer.add_tensor(name, np.ascontiguousarray(onnx.numpy_helper.to_array(t)))
for n in graph.node:
    attrs = {}
    for a in n.attribute:
        v = onnx.helper.get_attribute_value(a)
        if isinstance(v, onnx.TensorProto):
            arr = onnx.numpy_helper.to_array(v)
            attrs["dims"] = list(arr.shape)
            v = np.clip(arr.astype(float).flatten(), -1e9, 1e9).tolist()
        if isinstance(v, bytes):
            v = v.decode()
        attrs[a.name] = v
    nodes.append([n.op_type, list(n.input), list(n.output), attrs])
writer.add_string("piper.front",json.dumps(dict(params=params,nodes=nodes),separators=(",",":")))
writer.write_header_to_file()
writer.write_kv_data_to_file()
writer.write_tensors_to_file()
writer.close()
print("front hash",hashlib.sha256(Path("front.gguf").read_bytes()).hexdigest())
enc=ort.InferenceSession("front.onnx")
alphabet=json.loads(Path("voice.onnx.json").read_text())["phoneme_id_map"]
dec=ort.InferenceSession("decoder.onnx")
for i,text in enumerate(["Dzień dobry.", "Która jest godzina?", TEXTS[0]]):
    ids=encode(text,alphabet)
    z,v=enc.run(["/Mul_7_output_0","/Unsqueeze_output_0"],dict(input=np.array([ids],np.int64),
        input_lengths=np.array([len(ids)],np.int64),sid=np.array([i],np.int64),scales=np.array([0,1,0],np.float32)))
    Path(f"case{i}").write_text(json.dumps([ids,i,z.shape[-1]]))
    Path(f"expected{i}").write_bytes(z.tobytes()+v.tobytes()+dec.run(None,{"/Mul_7_output_0":z,"/Unsqueeze_output_0":v})[0].tobytes())
