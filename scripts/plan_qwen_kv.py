# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Offline dense KV planning only. No runtime allocation or device probing."""

from scripts.estimate_qwen_kv_payload import estimate_kv_payload


def plan_kv(report, budget_bytes, *, reserve_bytes=0, sequences=1,
            requested_tokens=4096, block_tokens=1, key_bytes=2, value_bytes=2):
    """Return full usable blocks per sequence, excluding reserved bytes.

    Input is an observed Qwen2 prefix. For example, plan_kv(report, 2**28,
    sequences=2, block_tokens=16) shares 256 MiB across two sequences.
    Shortfall is measured against requested_tokens, even above model limits.
    Remaining bytes exclude reserve. Weights and runtime overhead are not
    estimated. Zero tokens means even one complete block cannot be offered.
    """
    if type(budget_bytes) is not int or not 0 <= budget_bytes <= 2**63 - 1:
        raise ValueError("Invalid byte budget")
    if type(reserve_bytes) is not int or not 0 <= reserve_bytes <= budget_bytes:
        raise ValueError("Invalid reserve")
    unit = estimate_kv_payload(report, 1, key_bytes, value_bytes)
    if type(sequences) is not int or sequences < 1:
        raise ValueError("Invalid sequence count")
    if type(requested_tokens) is not int or requested_tokens < 1:
        raise ValueError("Invalid requested context")
    if type(block_tokens) is not int or block_tokens < 1:
        raise ValueError("Invalid KV block size")
    available = budget_bytes - reserve_bytes
    stride = unit["bytesPerToken"] * sequences
    ceilings = {"planner": 4096, "model": report["observed"]["qwen2.context_length"],
                "request": requested_tokens, "budget": available // stride}
    raw = min(ceilings.values())
    limits = [name for name, tokens in ceilings.items() if tokens == raw]
    limit = raw - raw % block_tokens
    if limit < raw:
        limits.append("block")
    payload = limit * stride
    return {
        "scope": unit["scope"],
        "limits": limits,
        "bytesPerToken": unit["bytesPerToken"],
        "metadataComplete": unit["metadataComplete"],
        "shortfallTokensPerSequence": requested_tokens - limit,
        "sequences": sequences,
        "tokensPerSequence": limit,
        "payloadBytes": payload,
        "reservedBytes": reserve_bytes,
        "remainingBytes": available - payload,
    }
