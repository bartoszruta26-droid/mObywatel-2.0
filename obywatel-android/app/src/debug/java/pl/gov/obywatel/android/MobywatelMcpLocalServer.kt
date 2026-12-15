// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.*
import kotlinx.io.readByteArray
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean

/** Experimental debug-only, read-only MCP listener.
 * No document, mail, filesystem, command execution, LAN listener or automatic startup. */
internal class MobywatelMcpLocalServer(appVersion: String) {
    companion object {
        const val PORT = 8765
        const val URL = "http://127.0.0.1:8765/mcp"
    }

    private val revoked = AtomicBoolean(false)
    private val protocol = MobywatelMcpProtocol(appVersion)
    val token: String = ByteArray(32).also { SecureRandom().nextBytes(it) }
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private val engine = embeddedServer(CIO, host = "127.0.0.1", port = PORT) {
        routing {
            route("/mcp") {
                post {
                    if (!allow(call)) return@post
                    val headers = call.request.headers
                    val accept = headers[HttpHeaders.Accept].orEmpty()
                    if (!accept.contains("application/json") || !accept.contains("text/event-stream")) {
                        call.respondText("", status = HttpStatusCode.NotAcceptable)
                        return@post
                    }
                    if (call.request.contentType().withoutParameters() != ContentType.Application.Json ||
                        headers[HttpHeaders.ContentEncoding] != null) {
                        call.respondText("", status = HttpStatusCode.UnsupportedMediaType)
                        return@post
                    }
                    val bytes = withTimeoutOrNull(3000) {
                        call.receiveChannel().readRemaining(MobywatelMcpProtocol.MAX_BYTES.toLong() + 1)
                            .readByteArray()
                    }
                    if (bytes == null) {
                        call.respondText("", status = HttpStatusCode.RequestTimeout)
                        return@post
                    }
                    if (bytes.size > MobywatelMcpProtocol.MAX_BYTES) {
                        call.respondText("", status = HttpStatusCode.PayloadTooLarge)
                        return@post
                    }
                    if (revoked.get()) {
                        call.respondText("", status = HttpStatusCode.Forbidden)
                        return@post
                    }
                    val response = protocol.handle(bytes)
                    if (response == null) call.respondText("", status = HttpStatusCode.Accepted)
                    else call.respondText(response.toString(), ContentType.Application.Json)
                }
                get {
                    if (allow(call)) {
                        call.response.headers.append(HttpHeaders.Allow, "POST")
                        call.respondText("", status = HttpStatusCode.MethodNotAllowed)
                    }
                }
                delete {
                    if (allow(call)) {
                        call.response.headers.append(HttpHeaders.Allow, "POST")
                        call.respondText("", status = HttpStatusCode.MethodNotAllowed)
                    }
                }
            }
        }
    }

    private suspend fun allow(call: ApplicationCall): Boolean {
        call.response.headers.append(HttpHeaders.CacheControl, "no-store")
        val headers = call.request.headers
        // Native clients only. Reject all browser Origins, including null.
        if (revoked.get() || headers.getAll(HttpHeaders.Host) != listOf("127.0.0.1:$PORT") ||
            headers.getAll(HttpHeaders.Origin) != null) {
            call.respondText("", status = HttpStatusCode.Forbidden)
            return false
        }
        if (!MobywatelMcpProtocol.supportsVersionHeader(headers.getAll("MCP-Protocol-Version"))) {
            call.respondText("", status = HttpStatusCode.BadRequest)
            return false
        }
        val auth = headers.getAll(HttpHeaders.Authorization)?.singleOrNull()
        if (auth == null || !MessageDigest.isEqual(auth.toByteArray(Charsets.UTF_8),
                ("Bearer " + token).toByteArray(Charsets.UTF_8))) {
            call.respondText("", status = HttpStatusCode.Unauthorized)
            return false
        }
        return true
    }

    @Synchronized fun start() {
        check(!revoked.get())
        engine.start(wait = false)
        if (revoked.get()) engine.stop(0, 250)
    }

    fun revoke() { revoked.set(true) }

    @Synchronized fun stop() {
        revoke()
        engine.stop(0, 250)
    }
}
