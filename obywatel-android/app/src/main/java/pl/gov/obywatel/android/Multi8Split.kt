// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

// Pinned Multi8 export. Split after node 6167 (/Mul_7). The two edges carry
// [1,192,frames] latent audio and [1,512,1] speaker conditioning.
// Copy protobuf fields verbatim, without a second 128 MB Java allocation.
internal object Multi8Split {
    private data class Recipe(val head: String, val spans: IntArray, val tail: String)
    private val front = Recipe("080812077079746f7263681a05322e302e313ad7d6a821", intArrayOf(23,889900,926761,25372970,84667082,43609511), "622c0a0f2f4d756c5f375f6f75747075745f3012190a17080112130a0208010a0308c0010a0812066672616d6573622a0a132f556e73717565657a655f6f75747075745f3012130a110801120d0a0208010a030880040a0208014202100f")
    private val decoder = Recipe("080812077079746f7263681a05322e302e313aebdbec1b", intArrayOf(889923,36849,26299731,58367351), "5a2c0a0f2f4d756c5f375f6f75747075745f3012190a17080112130a0208010a0308c0010a0812066672616d65735a2a0a132f556e73717565657a655f6f75747075745f3012130a110801120d0a0208010a030880040a02080162270a066f7574707574121d0a1b080112170a0208010a0208010a0208010a09120773616d706c65734202100f")
    private fun String.bytes() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun File.matches(hex: String): Boolean {
        val hash = MessageDigest.getInstance("SHA-256")
        inputStream().use { input ->
            val buf = ByteArray(131072)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                hash.update(buf,0,n)
            }
        }
        return hash.digest().contentEquals(hex.bytes())
    }

    private fun materialize(source: File, out: File, recipe: Recipe) {
        RandomAccessFile(source,"r").use { input ->
            out.outputStream().buffered().use { stream ->
                stream.write(recipe.head.bytes())
                val buf = ByteArray(131072)
                for (i in recipe.spans.indices step 2) {
                    input.seek(recipe.spans[i].toLong())
                    var left = recipe.spans[i+1]
                    while (left>0) {
                        val n = minOf(left,buf.size)
                        input.readFully(buf,0,n)
                        stream.write(buf,0,n)
                        left -= n
                    }
                }
                stream.write(recipe.tail.bytes())
            }
        }
    }

    @Synchronized fun files(source: File, cache: File): Pair<File,File> {
        val dir = File(cache,"multi8-split-2221920b-v1")
        val first = File(dir,"front.onnx")
        val last = File(dir,"decoder.onnx")
        // A same-size damaged cache can otherwise reach QNN/NNAPI graph finalization.
        if (first.length()==69872498L && last.length()==58404358L &&
            first.matches("089345121d8d5cf611f1772b64cdef64609fef3293fc00e7be67cad8ebaf608c") &&
            last.matches("00fb2f3b12ba9ed53992e0fe163b783ee747a90ba6ce20b6a3c6337d3ebdba90")) return first to last
        check(cache.usableSpace > 200000000L) { "Brak miejsca na tymczasowy dekoder Multi8" }
        check(source.matches("2221920b0d7b2d0730eb2d28ab1c3374ef84321b18c4cf2b54420076add02eb4"))
        val stage = File(cache,"multi8-stage-"+java.util.UUID.randomUUID())
        check(stage.mkdir())
        try {
            val a = File(stage,first.name)
            val b = File(stage,last.name)
            materialize(source,a,front)
            materialize(source,b,decoder)
            check(a.matches("089345121d8d5cf611f1772b64cdef64609fef3293fc00e7be67cad8ebaf608c"))
            check(b.matches("00fb2f3b12ba9ed53992e0fe163b783ee747a90ba6ce20b6a3c6337d3ebdba90"))
            check(dir.deleteRecursively() && stage.renameTo(dir))
            return first to last
        } finally { stage.deleteRecursively() }
    }
}

internal fun multi8Samples(frames: Long): Long {
    require(frames in 1L..(22050L*90/256))
    return frames*256
}
