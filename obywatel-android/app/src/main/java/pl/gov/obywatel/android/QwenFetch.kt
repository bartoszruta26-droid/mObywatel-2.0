// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.work.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal data class QwenPart(val name: String, val size: Long, val hash: String, val source: String? = null)
internal data class QwenPack(val title: String, val repo: String, val revision: String, val parts: List<QwenPart>, val compact: Boolean = false, val medical: Boolean = false) {
    val onnx get() = parts.first().name.endsWith(".onnx")
    val key get() = "qwen-" + revision + if (compact) "-" + parts.first().hash.take(16) else ""
    val requiredRam get() = parts.sumOf { it.size } + if (onnx) 960_000_000L else 768_000_000L
    fun fitsAvailable(available: Long, threshold: Long) =
        (parts.size == 1 || onnx) && available - threshold > requiredRam
}
internal const val BIELIK_REPO = "second-state/Bielik-4.5B-v3.0-Instruct-GGUF"
internal val qwenPacks = listOf(
    QwenPack("Bielik 4.5B v3.0 Instruct Q4_K_M • polski", BIELIK_REPO, "5ed9534f824c7c184c21320f4d339e75569d0987", listOf(
        QwenPart("Bielik-4.5B-v3.0-Instruct-Q4_K_M.gguf",2878886912L,"39fb78db7c5e1582d3ef5bded109cd98606aabd5acbb5c98601155174b6763e1"))),
    QwenPack("Qwen3 0.6B Q8", "Qwen/Qwen3-0.6B-GGUF", "23749fefcc72300e3a2ad315e1317431b06b590a", listOf(
        QwenPart("Qwen3-0.6B-Q8_0.gguf",639446688L,"9465e63a22add5354d9bb4b99e90117043c7124007664907259bd16d043bb031"))),
    QwenPack("Qwen2.5 0.5B Instruct Q4", "Qwen/Qwen2.5-0.5B-Instruct-GGUF", "9217f5db79a29953eb74d5343926648285ec7e67", listOf(
        QwenPart("qwen2.5-0.5b-instruct-q4_k_m.gguf",491400032L,"74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"))),
    QwenPack("Qwen4 9B Preview • AGofficial", "AGofficial/Qwen4-9b-Preview", "d1dce3b186b28cff5f226a9dcd6fa0c3f3ee3f7a", listOf(
        QwenPart("Qwen4-9B-Preview.gguf",3270983104L,"56f1e966d69d2a57fc72c82b6246a3e7f6630d195622f639340c00d67c1baf63"))),
    QwenPack("Qwen4 35B A3B Q4", "ggml-org/Qwen4-35B-A3B-GGUF", "3491e7cd686ae33d406931faf76db98fc6cb9c06", listOf(
        QwenPart("Qwen4-35B-A3B-Q4_K_M-00001-of-00003.gguf",10948032L,"3541f3a49fa532033534566924d059f408365636fb0bb7e43743e3a1868e972c"),
        QwenPart("Qwen4-35B-A3B-Q4_K_M-00002-of-00003.gguf",27989660224L,"5adee87dac6970b651dae0221d822f8ffbe99f3dbd49b9f654c750ae091a0634"),
        QwenPart("Qwen4-35B-A3B-Q4_K_M-00003-of-00003.gguf",4897230240L,"70d8ede707bb6c36bdd91c3d728b76378e61a991177cdcc7b65bee70dde5f5e7"))),
    QwenPack("Qwen3 0.6B Q3_K_M • GGUF", "unsloth/Qwen3-0.6B-GGUF", "50968a4468ef4233ed78cd7c3de230dd1d61a56b", listOf(
        QwenPart("Qwen3-0.6B-Q3_K_M.gguf", 347127488L, "30bb9f9222cf58c076277879881a24e7127a10be32076d76d8c70f8defc01f5d")), compact = true),
    QwenPack("Qwen3 0.6B Q4_K_M • GGUF", "unsloth/Qwen3-0.6B-GGUF", "50968a4468ef4233ed78cd7c3de230dd1d61a56b", listOf(
        QwenPart("Qwen3-0.6B-Q4_K_M.gguf", 396705472L, "ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a")), compact = true),
    QwenPack("Qwen3 0.6B Q5_K_M • GGUF", "unsloth/Qwen3-0.6B-GGUF", "50968a4468ef4233ed78cd7c3de230dd1d61a56b", listOf(
        QwenPart("Qwen3-0.6B-Q5_K_M.gguf", 444415680L, "03c6e2127d155b89c21a512954010486b1e00e1a9eebdfad650d03b53ab4c74a")), compact = true),
    QwenPack("Qwen3 0.6B Q6_K • GGUF", "unsloth/Qwen3-0.6B-GGUF", "50968a4468ef4233ed78cd7c3de230dd1d61a56b", listOf(
        QwenPart("Qwen3-0.6B-Q6_K.gguf", 495107776L, "1c15a88244c9e852516e5ba0e394fc97f2182f1f2757413fb99fe6a9214c033b")), compact = true),
    QwenPack("qwen2.5 0.5b instruct q2_k • GGUF", "Qwen/Qwen2.5-0.5B-Instruct-GGUF", "9217f5db79a29953eb74d5343926648285ec7e67", listOf(
        QwenPart("qwen2.5-0.5b-instruct-q2_k.gguf", 415182688L, "9ee36184e616dfc76df4f5dd66f908dbde6979524ae36e6cefb67f532f798cb8")), compact = true),
    QwenPack("qwen2.5 0.5b instruct q3_k_m • GGUF", "Qwen/Qwen2.5-0.5B-Instruct-GGUF", "9217f5db79a29953eb74d5343926648285ec7e67", listOf(
        QwenPart("qwen2.5-0.5b-instruct-q3_k_m.gguf", 432041824L, "590d2479d401db206fe12a4562294d2de6211e06338a6e34fbad64b32f1469d0")), compact = true),
    QwenPack("qwen2.5 0.5b instruct q4_0 • GGUF", "Qwen/Qwen2.5-0.5B-Instruct-GGUF", "9217f5db79a29953eb74d5343926648285ec7e67", listOf(
        QwenPart("qwen2.5-0.5b-instruct-q4_0.gguf", 428730208L, "7671c0c304e6ce5a7fc577bcb12aba01e2c155cc2efd29b2213c95b18edaf6ed")), compact = true),
    QwenPack("qwen2.5 0.5b instruct q5_k_m • GGUF", "Qwen/Qwen2.5-0.5B-Instruct-GGUF", "9217f5db79a29953eb74d5343926648285ec7e67", listOf(
        QwenPart("qwen2.5-0.5b-instruct-q5_k_m.gguf", 522186592L, "041474553fcabfc2a2d67903f9d2c2e50bd92528e670da4f33b5d0ce6e59fd55")), compact = true),
    QwenPack("qwen2.5 0.5b instruct q6_k • GGUF", "Qwen/Qwen2.5-0.5B-Instruct-GGUF", "9217f5db79a29953eb74d5343926648285ec7e67", listOf(
        QwenPart("qwen2.5-0.5b-instruct-q6_k.gguf", 650379104L, "2f82233630c349ccf6b8daccf48f9a7865713d9f08a2eadfa456cebe9b97c7f5")), compact = true),
    QwenPack("qwen2.5 0.5b instruct q8_0 • GGUF", "Qwen/Qwen2.5-0.5B-Instruct-GGUF", "9217f5db79a29953eb74d5343926648285ec7e67", listOf(
        QwenPart("qwen2.5-0.5b-instruct-q8_0.gguf", 675710816L, "ca59ca7f13d0e15a8cfa77bd17e65d24f6844b554a7b6c12e07a5f89ff76844e")), compact = true),
    QwenPack("smollm2 360m instruct q8_0 • GGUF", "HuggingFaceTB/SmolLM2-360M-Instruct-GGUF", "593b5a2e04c8f3e4ee880263f93e0bd2901ad47f", listOf(
        QwenPart("smollm2-360m-instruct-q8_0.gguf", 386404992L, "48ab3034d0dd401fbc721eb1df3217902fee7dab9078992d66431f09b7750201")), compact = true),
    QwenPack("SmolLM2 135M Instruct Q4_K_M • GGUF", "bartowski/SmolLM2-135M-Instruct-GGUF", "09816acd5d99df7be770d85ea30822623dab342c", listOf(
        QwenPart("SmolLM2-135M-Instruct-Q4_K_M.gguf", 105454432L, "2e8040ceae7815abe0dcb3540b9995eaa1fa0d2ca9e797d0a635ae4433c68c2d")), compact = true),
    QwenPack("SmolLM2 135M Instruct Q8_0 • GGUF", "bartowski/SmolLM2-135M-Instruct-GGUF", "09816acd5d99df7be770d85ea30822623dab342c", listOf(
        QwenPart("SmolLM2-135M-Instruct-Q8_0.gguf", 144811360L, "5a1395716f7913741cc51d98581b9b1228d80987a9f7d3664106742eb06bba83")), compact = true),
    QwenPack("Qwen2.5 Coder 0.5B Instruct Q4_K_M • GGUF", "bartowski/Qwen2.5-Coder-0.5B-Instruct-GGUF", "69a2c192eed24297fb09a34d8ba948b8624cc3e2", listOf(
        QwenPart("Qwen2.5-Coder-0.5B-Instruct-Q4_K_M.gguf", 397808288L, "0128e77564e43d40682f82d7ebe8a9abdf0c24c8f55fa85629f8cc156b1b6560")), compact = true),
    QwenPack("Llama 3.2 1B Instruct Q4_K_M • GGUF", "bartowski/Llama-3.2-1B-Instruct-GGUF", "067b946cf014b7c697f3654f621d577a3e3afd1c", listOf(
        QwenPart("Llama-3.2-1B-Instruct-Q4_K_M.gguf", 807694464L, "6f85a640a97cf2bf5b8e764087b1e83da0fdb51d7c9fab7d0fece9385611df83")), compact = true),
    QwenPack("DeepSeek R1 Distill Qwen 1.5B Q2_K • GGUF", "bartowski/DeepSeek-R1-Distill-Qwen-1.5B-GGUF", "9cc28b17e86fa2415fcb070f8ee5ec27c965aa61", listOf(
        QwenPart("DeepSeek-R1-Distill-Qwen-1.5B-Q2_K.gguf", 752880224L, "902a0f3910078db0fdb1cf58686d36160794b96e4698eae577fb18b35f2b0d87")), compact = true),
    QwenPack("Qwen2.5 0.5B Instruct • ONNX INT8", "onnx-community/Qwen2.5-0.5B-Instruct", "516c8d04add8a80c5228f32102b57953b8d421a9", listOf(
        QwenPart("model_int8.onnx", 512096557L, "41834041ab1b29eff9fc592f1a29a1844133aea35832ea9fa91682be13016100", "onnx-community/Qwen2.5-0.5B-Instruct/resolve/516c8d04add8a80c5228f32102b57953b8d421a9/onnx/model_int8.onnx"),
        QwenPart("qwen2.5-0.5b-instruct-q2_k.gguf", 415182688L, "9ee36184e616dfc76df4f5dd66f908dbde6979524ae36e6cefb67f532f798cb8", "Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/9217f5db79a29953eb74d5343926648285ec7e67/qwen2.5-0.5b-instruct-q2_k.gguf")), compact = true),
    QwenPack("Qwen3 0.6B • ONNX INT8", "onnx-community/Qwen3-0.6B-ONNX", "558750086ed49d78cb701ed6fa85af33fd16453f", listOf(
        QwenPart("model_int8.onnx", 617687478L, "d93222c672992a398eeea3a4a1ca025738efd9a18ba5f1691419ff8ae23a8e75", "onnx-community/Qwen3-0.6B-ONNX/resolve/558750086ed49d78cb701ed6fa85af33fd16453f/onnx/model_int8.onnx"),
        QwenPart("Qwen3-0.6B-Q3_K_M.gguf", 347127488L, "30bb9f9222cf58c076277879881a24e7127a10be32076d76d8c70f8defc01f5d", "unsloth/Qwen3-0.6B-GGUF/resolve/50968a4468ef4233ed78cd7c3de230dd1d61a56b/Qwen3-0.6B-Q3_K_M.gguf")), compact = true),
    QwenPack("Qwen2 0.5B Instruct Q4_K_M • GGUF", "bartowski/Qwen2-0.5B-Instruct-GGUF", "a641934b5ba7a4b798fdc6aaf1138ce156ae7da1", listOf(
        QwenPart("Qwen2-0.5B-Instruct-Q4_K_M.gguf", 397805248L, "ca7490f00135c413e0827cbc27333985f937188c19caa2321365644211a3ed4a")), compact = true),
    QwenPack("SmolLM2 360M Instruct Q4_K_M • GGUF", "bartowski/SmolLM2-360M-Instruct-GGUF", "7be6f65f1db715fe5dc5a4634c0d459b4eed42ec", listOf(
        QwenPart("SmolLM2-360M-Instruct-Q4_K_M.gguf", 270590880L, "2fa3f013dcdd7b99f9b237717fa0b12d75bbb89984cc1274be1471a465bac9c2")), compact = true),
    QwenPack("Qwen2.5 1.5B Instruct Q2_K • GGUF", "bartowski/Qwen2.5-1.5B-Instruct-GGUF", "9eadc66189c7641e1ddd226b8267a9119b2ce2d4", listOf(
        QwenPart("Qwen2.5-1.5B-Instruct-Q2_K.gguf", 676304992L, "a8880f0de2348db67d00519ef7f4b40326ef67012bf5f2e90bd1d47474e2355c")), compact = true),
    QwenPack("LFM2 350M Q4_K_M • GGUF", "unsloth/LFM2-350M-GGUF", "d70a1c657baf5aff4a2258488fa8c5884b595bb6", listOf(
        QwenPart("LFM2-350M-Q4_K_M.gguf", 229309152L, "15ded463c01b6b6f6fe6a5f8ea6b87902aef9f7191bcc9c110c5591fe2f69282")), compact = true),
    QwenPack("LFM2 700M Q4_K_M • GGUF", "unsloth/LFM2-700M-GGUF", "f1cc67b22f34795733c55660690475889641d181", listOf(
        QwenPart("LFM2-700M-Q4_K_M.gguf", 468624096L, "1f1672fa163d9d6784c87172e8f53ea0ca41bbaeb01391636bc4e40d18b8f1d9")), compact = true),
    QwenPack("gemma 3 270m it Q4_K_M • GGUF", "unsloth/gemma-3-270m-it-GGUF", "c90975dbd40c0c7b275fefaae758c3415c906238", listOf(
        QwenPart("gemma-3-270m-it-Q4_K_M.gguf", 253115424L, "b1baabd6b729e4041822220d3e648e00d99cac5df86b10dffb77bcccf0688e39")), compact = true),
    QwenPack("gemma 3 1b it Q4_K_M • GGUF", "unsloth/gemma-3-1b-it-GGUF", "f0b45be0aac41bd6a100a4b5734cad5f67255bfb", listOf(
        QwenPart("gemma-3-1b-it-Q4_K_M.gguf", 806058272L, "8270790f3ab69fdfe860b7b64008d9a19986d8df7e407bb018184caa08798ebd")), compact = true),
    QwenPack("Qwen3.8 Distill 0.6B • Q2_K_L • GGUF", "piskle/Qwen3.8-0.6B-GGUF", "387b0dd7f002377ea013eee98e54a512e48954e9", listOf(
        QwenPart("Qwen3.8-0.6B.Q2_K_L.gguf", 333918752L, "58e3e2b98b29a5c5fc0acbe8efa0dc3b8e93606654b82e0aace108d677f62d79")), compact = true),
    QwenPack("Qwen3.8 Distill 0.6B • Q3_K_M • GGUF", "piskle/Qwen3.8-0.6B-GGUF", "387b0dd7f002377ea013eee98e54a512e48954e9", listOf(
        QwenPart("Qwen3.8-0.6B.Q3_K_M.gguf", 347127328L, "cd877195d4a13704f80397370e32b3c7b051bfd398a8a981c588a8b090a4032d")), compact = true),
    QwenPack("Qwen3.8 Distill 0.6B • Q4_0 • GGUF", "piskle/Qwen3.8-0.6B-GGUF", "387b0dd7f002377ea013eee98e54a512e48954e9", listOf(
        QwenPart("Qwen3.8-0.6B.Q4_0.gguf", 381566496L, "532ddf6792a67fddb515c4777f474071744347da304eeef47ac8468a845d3e5a")), compact = true),
    QwenPack("Qwen3.8 Distill 0.6B • Q4_1 • GGUF", "piskle/Qwen3.8-0.6B-GGUF", "387b0dd7f002377ea013eee98e54a512e48954e9", listOf(
        QwenPart("Qwen3.8-0.6B.Q4_1.gguf", 409091616L, "ca3345eec83aa0f2dafe2f54218a0bb3f0edcac393a2fd8f956d0e30e739f198")), compact = true),
    QwenPack("Qwen3.8 Distill 0.6B • Q4_K_M • GGUF", "piskle/Qwen3.8-0.6B-GGUF", "387b0dd7f002377ea013eee98e54a512e48954e9", listOf(
        QwenPart("Qwen3.8-0.6B.Q4_K_M.gguf", 396705312L, "9c1f8107f01ee0f59cb24d4c357ee62faa180543f842dfc170ffa208448073ca")), compact = true),
    QwenPack("Qwen3.8 Distill 0.6B • Q5_K_M • GGUF", "piskle/Qwen3.8-0.6B-GGUF", "387b0dd7f002377ea013eee98e54a512e48954e9", listOf(
        QwenPart("Qwen3.8-0.6B.Q5_K_M.gguf", 444415520L, "6e02d2efb14f7518271e0a1e18871c2ec9ca68efab0945f2906cb6069019f2db")), compact = true),
    QwenPack("Qwen3.8 Distill 0.6B • Q6_K • GGUF", "piskle/Qwen3.8-0.6B-GGUF", "387b0dd7f002377ea013eee98e54a512e48954e9", listOf(
        QwenPart("Qwen3.8-0.6B.Q6_K.gguf", 495107616L, "bd23ebf90bbe597d54922b4894782f47e6e7f0f6d25d2b7eaa0c5d325d6a93f5")), compact = true),
    QwenPack("Qwen3.8 Distill 0.6B • Q8_0 • GGUF", "piskle/Qwen3.8-0.6B-GGUF", "387b0dd7f002377ea013eee98e54a512e48954e9", listOf(
        QwenPart("Qwen3.8-0.6B.Q8_0.gguf", 639447584L, "772b7a8b01bb4cfd18dff931f8f1c083dc9dfb05262158cf0aeba68d05476c22")), compact = true),
    QwenPack("BioXP 0.5B • MedMCQA • Q4_K_M", "mradermacher/BioXP-0.5B-MedMCQA-GGUF", "d7ab53858353cf1e70c6dd1c7ef5038a8b55f5ea", listOf(
        QwenPart("BioXP-0.5B-MedMCQA.Q4_K_M.gguf", 397808640L, "91472e349cea8432b56006d51f28a870222e8efeb204f51ee620756fc52cc847")), compact = true, medical = true),
    QwenPack("MedIntel AI 0.5B • MedQuAD • Q8_0", "gopichand55k/MedIntel-AI", "9407fd3da9ae2f8775739d5ffb96b427ceae7058", listOf(
        QwenPart("medintel-qwen2.5-0.5b-q8_0.gguf", 531067872L, "e89a6cf346b636f2ca570612cb103e87742c3415bf7e73b335f1002512eef422")), compact = true, medical = true),
    QwenPack("OpenMed Qwen3 0.6B • WSP Clinical • Q4_K_M", "OpenMed/Qwen3-0.6B-WSP-Clinical-GGUF", "ea131214e98eb356e0d05cd43d685162b267ebcc", listOf(
        QwenPart("qwen3-0.6b-wsp-clinical-q4_k_m.gguf", 484220960L, "e31e614f7a0821c6e620c38881052400f81034214572072bfda3d0790169c13b")), compact = true, medical = true)
)

// Conservative initial filter only. File size cannot prove runtime support.
internal fun QwenPack.tabletCandidate(ramBytes: Long): Boolean =
    parts.sumOf { it.size } <= ramBytes / 2

internal fun validQwenRange(header: String?, offset: Long, size: Long) =
    offset in 0 until size && header == "bytes $offset-${size-1}/$size"

internal class QwenFetchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val pack = qwenPacks.singleOrNull { it.key == inputData.getString("pack") }
            ?: return@withContext Result.failure()
        val dir = File(applicationContext.noBackupFilesDir, pack.key)
        dir.mkdirs()
        try {
            java.io.RandomAccessFile(File(dir,"lock"),"rw").use { lock ->
                val held = try { lock.channel.tryLock() } catch (_: java.nio.channels.OverlappingFileLockException) { null }
                if (held == null) return@withContext Result.retry()
                val remaining = pack.parts.sumOf { p ->
                    p.size - maxOf(File(dir,p.name).length(), File(dir,p.name+".part").length()).coerceAtMost(p.size)
                }
                if (dir.usableSpace < remaining + 256_000_000L)
                    return@withContext Result.failure(workDataOf("error" to "Za mało miejsca"))
                for (p in pack.parts) {
                    ensureActive()
                    val file = File(dir,p.name)
                    val temp = File(dir,p.name+".part")
                    if (file.length() == p.size) {
                        try {
                            verifyQwenFile(file.canonicalFile, p)
                            continue
                        } catch (_: IllegalArgumentException) { check(file.delete()) }
                    }
                    if (temp.length() > p.size) temp.delete()
                    if (temp.length() < p.size) fetch(pack,p,temp)
                    if (temp.length() != p.size) throw java.io.IOException()
                    val digest = MessageDigest.getInstance("SHA-256")
                    temp.inputStream().use { input ->
                        val buf = ByteArray(262144)
                        while (true) {
                            ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            digest.update(buf,0,n)
                        }
                    }
                    if (digest.digest().joinToString("") { "%02x".format(it) } != p.hash) {
                        temp.delete()
                        return@withContext Result.failure(workDataOf("error" to "Niezgodna suma SHA-256"))
                    }
                    check(temp.renameTo(file))
                }
            }
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (_: java.io.IOException) { if (runAttemptCount < 5) Result.retry() else Result.failure(workDataOf("error" to "Błąd połączenia lub zapisu pliku po ponowieniach")) }
        catch (_: SecurityException) { Result.failure(workDataOf("error" to "Brak uprawnień do pliku modelu")) }
        catch (_: IllegalArgumentException) { Result.failure(workDataOf("error" to "Nieprawidłowa odpowiedź serwera lub rozmiar pliku")) }
        catch (_: Exception) { Result.failure(workDataOf("error" to "Błąd weryfikacji lub zapisu modelu")) }
    }

    private suspend fun fetch(pack: QwenPack, p: QwenPart, temp: File) {
        val offset = temp.length()
        val source = p.source ?: "${pack.repo}/resolve/${pack.revision}/${p.name}"
        var url = URL("https://huggingface.co/$source?download=true")
        repeat(6) {
            require(url.protocol == "https" && (url.host == "huggingface.co" ||
                url.host.endsWith(".huggingface.co") || url.host.endsWith(".hf.co")))
            val c = url.openConnection() as HttpsURLConnection
            try {
                c.instanceFollowRedirects = false
                c.connectTimeout = 20000
                c.readTimeout = 45000
                c.setRequestProperty("Accept-Encoding","identity")
                if (offset > 0) c.setRequestProperty("Range","bytes=$offset-")
                val code = c.responseCode
                if (code in listOf(301,302,303,307,308)) {
                    url = URL(url,c.getHeaderField("Location"))
                    return@repeat
                }
                if (code == 429 || code >= 500) throw java.io.IOException()
                require(code == 200 || code == 206 && validQwenRange(c.getHeaderField("Content-Range"),offset,p.size))
                var written = if (code == 206) offset else 0L
                c.inputStream.use { input ->
                    java.io.FileOutputStream(temp,code == 206).use { out ->
                        val buf = ByteArray(131072)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            written += n
                            require(written <= p.size)
                            out.write(buf,0,n)
                        }
                    }
                }
                return
            } finally { c.disconnect() }
        }
        error("Redirect limit")
    }
}

@Composable
internal fun QwenDownloads(context: Context) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = !open }) { Text("Modele lokalne • GGUF i ONNX") }
    if (!open) return
    Text("Pobieranie w tle w sieci bez limitu danych. Wstrzymanie zachowuje części. Pliki prywatne po sprawdzeniu SHA-256 nie są automatycznie aktywowane w silniku.")
    val scope = rememberCoroutineScope()
    var testing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(activeQwen(context)) }
    var notice by remember { mutableStateOf("") }
    selected?.let { active ->
        Text("Aktywny w rozmowie lokalnej: " + active.title)
        TextButton(enabled = !testing, onClick = {
            context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE).edit().remove("checked").apply()
            selected = null
            notice = ""
        }) { Text("Wyłącz model lokalny") }
    }
    if (notice.isNotBlank()) Text(notice)
    val wm = remember(context) { WorkManager.getInstance(context) }
    fun memoryNow() = android.app.ActivityManager.MemoryInfo().also {
        context.getSystemService(android.app.ActivityManager::class.java)?.getMemoryInfo(it)
    }
    var memory by remember(context) { mutableStateOf(memoryNow()) }
    var all by remember { mutableStateOf(false) }
    Text("Wolne RAM: ${memory.availMem / 1000000} MB. Filtr uwzględnia rezerwę systemu i silnika. Test na urządzeniu jest konieczny.")
    Text("Przy około 2 GB wolnego RAM zacznij od profilu Standardowego. ONNX używa dodatkowego pliku GGUF wyłącznie do tokenizacji.")
    TextButton(onClick = { memory = memoryNow() }) { Text("Odśwież dostępny RAM") }
    TextButton(onClick = { all = !all }) { Text(if (all) "Filtruj według wolnego RAM" else "Pokaż wszystkie modele") }
    var medicalOnly by remember { mutableStateOf(false) }
    var distillOnly by remember { mutableStateOf(false) }
    TextButton(onClick = { medicalOnly = !medicalOnly; distillOnly = false }) {
        Text(if (medicalOnly) "Wróć do wszystkich modeli" else "Medycyna • nauka i badania")
    }
    if (medicalOnly) Text("Modele tekstowe, głównie anglojęzyczne. Test aktywacji sprawdza generowanie, nie poprawność kliniczną.")
    TextButton(onClick = { distillOnly = !distillOnly; medicalOnly = false }) {
        Text(if (distillOnly) "Wróć do pełnej listy" else "Tylko Qwen3.8 Distill")
    }
    if (distillOnly) Text("Eksperymentalna destylacja Qwen3 0.6B od piskle. Język treningu: angielski. Na początek wybierz Q4_K_M i profil Standardowy.")
    for (pack in qwenPacks.filter { !medicalOnly || it.medical }.filter { !distillOnly || it.repo == "piskle/Qwen3.8-0.6B-GGUF" }.sortedBy { it.requiredRam }.filter {
        all || it == selected || it.fitsAvailable(memory.availMem, memory.threshold)
    }) key(pack.key) {
        val flow = remember(wm,pack.key) { wm.getWorkInfosForUniqueWorkFlow(pack.key) }
        val jobs by flow.collectAsState(initial = emptyList())
        val running = jobs.firstOrNull { !it.state.isFinished }
        val total = pack.parts.sumOf { it.size }
        var bytes by remember { mutableStateOf(0L) }
        var complete by remember { mutableStateOf(false) }
        LaunchedEffect(jobs) {
            do {
                val sizes = withContext(Dispatchers.IO) {
                    val dir = File(context.noBackupFilesDir,pack.key)
                    pack.parts.map { p ->
                        File(dir,p.name).length() to File(dir,p.name+".part").length()
                    }
                }
                bytes = sizes.sumOf { maxOf(it.first,it.second) }
                complete = sizes.indices.all { sizes[it].first == pack.parts[it].size }
                if (running != null) delay(1500)
            } while (running != null)
        }
        Text(pack.title + " • " + bytes/1000000 + " / " + total/1000000 + " MB")
        if (pack.medical) Text("Wyłącznie edukacja i badania. Bez oceny obrazów, diagnozy i leczenia.")
        if (pack.repo == BIELIK_REPO) {
            Text("SpeakLeash • kwantyzacja Second State. Test aktywacji wymaga poprawnej odpowiedzi na pytanie o stolicę Polski.")
        }
        if (pack.repo.startsWith("AGofficial/")) {
            Text("Nieoficjalny wariant eksperymentalny qwen4exp. Obsługa w silniku Androida niepotwierdzona. Przed aktywacją wymagany test generowania.")
        }
        if (!pack.fitsAvailable(memory.availMem, memory.threshold)) Text("Poza aktualnym budżetem pamięci lub model wieloczęściowy.")
        if (pack.onnx) Text("Eksperymentalny ONNX CPU • maksymalnie 2048 tokenów kontekstu.")
        when {
            running != null -> {
                Text(if (running.state == WorkInfo.State.RUNNING) "Pobieranie i weryfikacja" else "W kolejce")
                TextButton(onClick = { wm.cancelUniqueWork(pack.key) }) { Text("Wstrzymaj") }
            }
            complete -> {
                if (selected != pack) TextButton(enabled = !testing, onClick = {
                    val request = OneTimeWorkRequestBuilder<QwenFetchWorker>()
                        .setInputData(workDataOf("pack" to pack.key))
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED)
                            .setRequiresStorageNotLow(true).build()).build()
                    wm.enqueueUniqueWork(pack.key, ExistingWorkPolicy.KEEP, request)
                }) { Text("Ponownie sprawdź lub napraw pobranie") }
                if (pack.parts.size != 1 && !pack.onnx) Text("Pobrano części. Silnik wymaga pojedynczego pliku.")
                else Button(enabled = !testing, onClick = {
                    testing = true
                    notice = "Sprawdzam SHA-256, pamięć i generowanie: " + pack.title
                    scope.launch {
                        try {
                            val reason = java.util.concurrent.atomic.AtomicReference<String?>(null)
                            if (DownloadedQwen(context.applicationContext, pack).activate({ reason.compareAndSet(null, it) })) {
                                selected = pack
                                notice = if (pack.repo == BIELIK_REPO) "Bielik poprawnie odpowiedział na pytanie kontrolne. Aktywny w rozmowie." else "Silnik wygenerował tekst. Model aktywny w nowych rozmowach."
                            } else notice = reason.get() ?: "Nie aktywowano modelu."
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { notice = "Błąd weryfikacji lub generowania." }
                        catch (_: LinkageError) { notice = "Brak natywnego silnika dla tego urządzenia." }
                        finally { testing = false }
                    }
                }) { Text("Testuj i aktywuj") }
            }
            else -> {
                jobs.firstOrNull { it.state == WorkInfo.State.FAILED }?.let {
                    Text(it.outputData.getString("error") ?: "Nie udało się pobrać modelu")
                }
                Button(onClick = {
                    val request = OneTimeWorkRequestBuilder<QwenFetchWorker>()
                        .setInputData(workDataOf("pack" to pack.key))
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED)
                            .setRequiresStorageNotLow(true).build()).build()
                    wm.enqueueUniqueWork(pack.key,ExistingWorkPolicy.KEEP,request)
                }) { Text(if (bytes > 0) "Wznów" else "Pobierz w tle") }
            }
        }
    }
}
