# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Arithmetic-only estimate of an unpadded dense Qwen2 KV payload.

This is not a native runtime memory estimator or an installation decision.
"""


def _integer(value, minimum, maximum):
    if type(value) is not int or not minimum <= value <= maximum:
        raise ValueError("Invalid dimension or element width")
    return value


def estimate_kv_payload(report, context_tokens, key_bytes=2, value_bytes=2):
    if (type(report) is not dict or report.get("result") != "PREFIX_OBSERVED"
            or report.get("stopReason") not in ("ALL_ENTRIES", "ARRAY_NOT_READ",
                                                "BYTE_LIMIT", "ENTRY_LIMIT",
                                                "STRING_LIMIT", "KEY_LIMIT")):
        raise ValueError("Expected an observed GGUF metadata prefix")
    observed = report.get("observed")
    if type(observed) is not dict or observed.get("general.architecture") != "qwen2":
        raise ValueError("Expected observed Qwen2 architecture")
    complete = report["stopReason"] == "ALL_ENTRIES"
    max_context = _integer(observed.get("qwen2.context_length"), 1, 2**32 - 1)
    layers = _integer(observed.get("qwen2.block_count"), 1, 65536)
    embedding = _integer(observed.get("qwen2.embedding_length"), 1, 65536)
    heads = _integer(observed.get("qwen2.attention.head_count"), 1, 65536)
    if embedding % heads:
        raise ValueError("Nonintegral attention head dimension")
    kv_heads = _integer(observed.get("qwen2.attention.head_count_kv",
                                     heads if complete else None), 1, heads)
    if heads % kv_heads:
        raise ValueError("Incompatible attention head counts")
    default_dimension = embedding // heads if complete else None
    key_dimension = _integer(observed.get("qwen2.attention.key_length",
                                         default_dimension), 1, 65536)
    value_dimension = _integer(observed.get("qwen2.attention.value_length",
                                           default_dimension), 1, 65536)
    context = _integer(context_tokens, 1, min(max_context, 4096))
    key_width = _integer(key_bytes, 1, 4)
    value_width = _integer(value_bytes, 1, 4)
    per_token = layers * kv_heads * (key_dimension * key_width +
                                     value_dimension * value_width)
    total = per_token * context
    if total > 2**63 - 1:
        raise ValueError("Payload outside supported arithmetic range")
    return {"scope": "DENSE_KV_PAYLOAD_ARITHMETIC_ONLY",
            "contextTokens": context, "bytesPerToken": per_token,
            "payloadBytes": total, "keyElementBytes": key_width,
            "valueElementBytes": value_width,
            "metadataComplete": complete}


def context_for_kv_budget(report, budget_bytes, key_bytes=2, value_bytes=2):
    """Maximum tokens for dense KV alone. Zero means no token fits."""
    budget = _integer(budget_bytes, 0, 2**63 - 1)
    unit = estimate_kv_payload(report, 1, key_bytes, value_bytes)
    return min(4096, report["observed"]["qwen2.context_length"],
               budget // unit["bytesPerToken"])
