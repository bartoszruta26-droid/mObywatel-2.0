# SPDX-License-Identifier: EUPL-1.2
"""Prepare a distributable Medium base once, without any tablet recordings."""
import hashlib
import json
from pathlib import Path
import sys
import zipfile


def split(model):
    import onnx
    from onnx import helper, numpy_helper
    graph = model.graph
    nodes = {o: n for n in graph.node for o in n.output}
    output, = graph.output
    last = nodes[output.name]
    if last.op_type != 'Tanh':
        raise ValueError('Expected final Tanh')
    conv = nodes[last.input[0]]
    if conv.op_type != 'Conv' or len(conv.input) != 2 or len(conv.output) != 1:
        raise ValueError('Expected bias-free final Conv1d')
    weights = next(w for w in graph.initializer if w.name == conv.input[1])
    kernel = numpy_helper.to_array(weights)
    if kernel.ndim != 3 or kernel.shape[0] != 1 or not 2 <= kernel.shape[1] <= 64:
        raise ValueError('Unexpected decoder dimensions')
    channels = kernel.shape[1]
    attrs = {a.name: helper.get_attribute_value(a) for a in conv.attribute}
    if attrs.get('group', 1) != 1:
        raise ValueError('Unexpected grouped convolution')
    attrs['group'] = channels
    weights.CopyFrom(numpy_helper.from_array(kernel.transpose(1, 0, 2).copy(), weights.name))
    conv.CopyFrom(helper.make_node('Conv', list(conv.input), [output.name], **attrs))
    graph.node.remove(last)
    output.type.tensor_type.shape.dim[1].dim_value = channels
    del graph.value_info[:]
    onnx.checker.check_model(model)
    return channels


def package(path, out):
    import onnx
    config = json.loads(Path(str(path)+'.json').read_text())
    if (config['phoneme_type'] != 'text' or config['num_speakers'] != 1
            or config['audio']['sample_rate'] != 22050 or config['reader_quality'] != 'MEDIUM'):
        raise ValueError('Expected Polish text Medium')
    config.pop('reader_source', None)
    model = onnx.load(path)
    config['mobile_channels'] = split(model)
    with zipfile.ZipFile(out, 'x', zipfile.ZIP_DEFLATED) as z:
        z.writestr('voice.onnx', model.SerializeToString())
        z.writestr('voice.onnx.json', json.dumps(config))
    print(hashlib.sha256(out.read_bytes()).hexdigest())


if __name__ == '__main__':
    package(Path(sys.argv[1]), Path(sys.argv[2]))
