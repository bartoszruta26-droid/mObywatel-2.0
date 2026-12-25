# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Bounded entry and array stopping order on fictitious GGUF bytes."""
import io
import struct
import unittest
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata


def field(name, kind, value=b""):
    key=name.encode("ascii")
    return struct.pack("<Q",len(key))+key+struct.pack("<I",kind)+value


class BoundedBytes(io.BytesIO):
    def __init__(self, data, end):
        super().__init__(data)
        self.end=end

    def read(self, size=-1):
        if size<0 or self.tell()+size>self.end:
            raise AssertionError("Reader crossed the synthetic stop boundary")
        return super().read(size)


class EntryCapPrecedenceTests(unittest.TestCase):
    def test_limit_before_array_is_not_mistaken_for_array_stop(self):
        architecture=field("general.architecture",8,struct.pack("<Q",5)+b"qwen2")
        dimension=field("qwen2.block_count",4,struct.pack("<I",17))
        array=field("tokenizer.ggml.tokens",9)
        prefix=struct.pack("<4sIQQ",b"GGUF",3,0,3)+architecture+dimension
        raw=prefix+array+b"unread fake array bytes"
        for limit,end,wanted in (
            (2,len(prefix),"ENTRY_LIMIT"),
            (3,len(prefix)+len(array),"ARRAY_NOT_READ"),
        ):
            with self.subTest(limit=limit),patch.object(metadata,"MAX_ENTRIES",limit):
                stream=BoundedBytes(raw,end)
                actual=metadata.inspect_metadata(stream)
                self.assertEqual(actual["result"],"PREFIX_OBSERVED")
                self.assertEqual(actual["stopReason"],wanted)
                self.assertEqual(actual["entriesObserved"],2)
                self.assertEqual(actual["bytesRead"],end)
                self.assertEqual(stream.tell(),end)
                self.assertEqual(actual["observed"],
                                 {"general.architecture":"qwen2","qwen2.block_count":17})


if __name__=="__main__":
    unittest.main()
