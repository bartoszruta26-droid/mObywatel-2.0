// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import java.security.MessageDigest

internal fun multi8FileId(model: File): String {
    require(model.length() in 1L..128000000L)
    val digest = MessageDigest.getInstance("SHA-256")
    model.inputStream().use { input ->
        val bytes = ByteArray(131072)
        while (true) {
            val count = input.read(bytes)
            if (count < 0) break
            digest.update(bytes, 0, count)
        }
    }
    val id = digest.digest().joinToString("") { "%02x".format(it) }
    return id
}

internal fun multi8VerifiedVariant(model: File): String {
    val manifest = File(model.path + ".sha256")
    require(manifest.length() == 64L)
    val id=multi8FileId(model)
    require(id == manifest.readText()) { "Niezgodna suma SHA-256 dekodera QDQ" }
    return id
}
