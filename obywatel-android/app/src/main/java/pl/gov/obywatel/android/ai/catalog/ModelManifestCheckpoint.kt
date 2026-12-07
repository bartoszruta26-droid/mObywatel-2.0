// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

/** Monotonic revision and digest of the exact signed catalog manifest. */
data class ModelManifestCheckpoint(
    val revision: Long,
    val manifestSha256: String
) {
    init {
        require(revision > 0L) { "Rewizja manifestu musi być dodatnia." }
        require(Regex("^[0-9a-f]{64}$").matches(manifestSha256)) {
            "Checkpoint manifestu musi zawierać kanoniczny SHA-256."
        }
    }
}
