// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal enum class BridgeLocalPhase { OPEN, CLOSED }

/** Aggregate local-model diagnostics only. No identities, grants, receipts or device access. */
internal class BridgeLocalStatus private constructor(
    val phase: BridgeLocalPhase,
    val activeConfirmations: Int,
    val occupiedSlots: Int
) {
    val profile: String get() = "LOCAL_MODEL"
    val transport: String get() = "NONE"
    val inactiveSlots: Int get() = occupiedSlots - activeConfirmations

    companion object {
        fun open(active: Int, occupied: Int): BridgeLocalStatus {
            require(occupied in 0..256 && active in 0..occupied)
            return BridgeLocalStatus(BridgeLocalPhase.OPEN, active, occupied)
        }
        fun closed() = BridgeLocalStatus(BridgeLocalPhase.CLOSED, 0, 0)
    }
}
