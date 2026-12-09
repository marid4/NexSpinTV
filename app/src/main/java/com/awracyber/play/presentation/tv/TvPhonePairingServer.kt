package com.awracyber.play.presentation.tv

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import kotlin.random.Random

data class PhonePairingPayload(
    val ytCookie: String,
    val ytApiKey: String,
    val jooxCookie: String
)

class TvPhonePairingServer(
    private val onPaired: (PhonePairingPayload) -> Unit
) {
    val pairingCode: String = Random.nextInt(100000, 999999).toString()
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    var boundPort: Int = 8765
        private set

    fun getLocalIpAddress(): String {
        return try {
            val candidates = mutableListOf<String>()
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val host = addr.hostAddress ?: continue
                        candidates.add(host)
                    }
                }
            }
            candidates.firstOrNull { it.startsWith("192.168.") }
                ?: candidates.firstOrNull { it.startsWith("10.") }
                ?: candidates.firstOrNull()
                ?: "127.0.0.1"
        } catch (_: Exception) {
            "127.0.0.1"
        }
    }

    fun start(scope: CoroutineScope, onStarted: (url: String, code: String) -> Unit) {
        stop()
        acceptJob = scope.launch(Dispatchers.IO) {
            val socket = try {
                ServerSocket(8765).also { boundPort = 8765 }
            } catch (_: Exception) {
                ServerSocket(0).also { boundPort = it.localPort }
            }
            serverSocket = socket
            val ip = getLocalIpAddress()
            val baseUrl = "http://$ip:$boundPort"
            withContext(Dispatchers.Main) {
                onStarted(baseUrl, pairingCode)
            }

            while (isActive && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    launch(Dispatchers.IO) {
                        handleClient(client)
                    }
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
    }

    private suspend fun handleClient(client: Socket) {
        client.use { sock ->
            sock.soTimeout = 10_000
            val input = BufferedInputStream(sock.getInputStream())
            val output = sock.getOutputStream()

            val headerBytes = StringBuilder()
            var prev = 0
            var cur: Int
            var contentLength = 0
            var line = StringBuilder()
            var firstLine = ""

            while (input.read().also { cur = it } != -1) {
                headerBytes.append(cur.toChar())
                if (cur == '\n'.code) {
                    val lineStr = line.toString().trim()
                    if (firstLine.isEmpty()) {
                        firstLine = lineStr
                    } else if (lineStr.startsWith("Content-Length:", ignoreCase = true)) {
                        contentLength = lineStr.substringAfter(":").trim().toIntOrNull() ?: 0
                    }
                    if (lineStr.isEmpty()) break
                    line = StringBuilder()
                } else if (cur != '\r'.code) {
                    line.append(cur.toChar())
                }
                prev = cur
            }

            val parts = firstLine.split(" ")
            val method = parts.getOrNull(0).orEmpty().uppercase()
            val pathWithQuery = parts.getOrNull(1).orEmpty()

            if (method == "POST" && pathWithQuery.startsWith("/pair")) {
                val bodyBytes = ByteArray(contentLength.coerceIn(0, 128 * 1024))
                var readTotal = 0
                while (readTotal < bodyBytes.size) {
                    val r = input.read(bodyBytes, readTotal, bodyBytes.size - readTotal)
                    if (r <= 0) break
                    readTotal += r
                }
                val body = String(bodyBytes, 0, readTotal, Charsets.UTF_8)
                val form = parseFormUrlEncoded(body)
                val submittedCode = form["code"].orEmpty().trim()

                if (submittedCode != pairingCode) {
                    sendHtml(
                        output,
                        status = "403 Forbidden",
                        html = buildResultPage(
                            success = false,
                            message = "Kode pairing salah. Periksa kode 6 digit yang tampil di layar TV Anda."
                        )
                    )
                    return
                }

                val payload = PhonePairingPayload(
                    ytCookie = form["ytCookie"].orEmpty().trim(),
                    ytApiKey = form["ytApiKey"].orEmpty().trim(),
                    jooxCookie = form["jooxCookie"].orEmpty().trim()
                )
                withContext(Dispatchers.Main) {
                    onPaired(payload)
                }
                sendHtml(
                    output,
                    status = "200 OK",
                    html = buildResultPage(
                        success = true,
                        message = "Data akun berhasil dikirim ke NexSpin TV! Anda dapat menutup halaman ini."
                    )
                )
            } else {
                val prefilledCode = if (pathWithQuery.contains("code=")) {
                    pathWithQuery.substringAfter("code=").substringBefore("&").take(6)
                } else ""
                sendHtml(
                    output,
                    status = "200 OK",
                    html = buildLoginFormPage(prefilledCode)
                )
            }
        }
    }

    private fun parseFormUrlEncoded(body: String): Map<String, String> {
        if (body.isBlank()) return emptyMap()
        return body.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
    }

    private fun sendHtml(output: OutputStream, status: String, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: text/html; charset=UTF-8\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    private fun buildLoginFormPage(prefilledCode: String): String = """
        <!DOCTYPE html>
        <html lang="id">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>NexSpin TV — Login dari HP</title>
          <style>
            body { font-family: system-ui, -apple-system, sans-serif; background: #0B0F17; color: #F1F5F9; margin: 0; padding: 20px; }
            .card { max-width: 460px; margin: 0 auto; background: #141B29; border: 1px solid #263248; border-radius: 16px; padding: 20px; }
            h1 { font-size: 20px; margin: 0 0 6px; color: #22D3EE; }
            p { font-size: 13px; color: #94A3B8; margin: 0 0 16px; line-height: 1.5; }
            label { display: block; font-size: 13px; font-weight: 600; margin: 12px 0 6px; color: #E2E8F0; }
            input, textarea { width: 100%; box-sizing: border-box; background: #0B111E; color: #F8FAFC; border: 1px solid #334155; border-radius: 10px; padding: 11px 12px; font-size: 14px; }
            textarea { min-height: 76px; resize: vertical; }
            .code-input { font-size: 22px; font-weight: 700; letter-spacing: 6px; text-align: center; color: #22D3EE; }
            button { width: 100%; margin-top: 18px; padding: 13px; border: 0; border-radius: 12px; background: linear-gradient(90deg, #06B6D4, #8B5CF6); color: #fff; font-size: 15px; font-weight: 700; cursor: pointer; }
            .hint { font-size: 12px; color: #64748B; margin-top: 4px; }
          </style>
        </head>
        <body>
          <div class="card">
            <h1>NexSpin TV — Login via HP</h1>
            <p>Masukkan kode 6 digit dari layar TV, lalu isi cookie atau API Key yang ingin disinkronkan ke NexSpin TV.</p>
            <form method="POST" action="/pair">
              <label for="code">Kode Pairing TV (6 Digit)</label>
              <input id="code" name="code" class="code-input" maxlength="6" required value="$prefilledCode" placeholder="000000" />

              <label for="ytCookie">Cookie YouTube / YT Music (Opsional)</label>
              <textarea id="ytCookie" name="ytCookie" placeholder="Tempel cookie SAPISID=...; SID=..."></textarea>
              <div class="hint">Kosongkan jika tidak ingin mengubah akun YouTube.</div>

              <label for="ytApiKey">YouTube Data API v3 Key (Opsional)</label>
              <input id="ytApiKey" name="ytApiKey" placeholder="AIzaSy..." />

              <label for="jooxCookie">Cookie JOOX Indonesia (Opsional)</label>
              <textarea id="jooxCookie" name="jooxCookie" placeholder="Tempel cookie wmid=...; session_key=..."></textarea>

              <button type="submit">Kirim &amp; Login ke TV</button>
            </form>
          </div>
        </body>
        </html>
    """.trimIndent()

    private fun buildResultPage(success: Boolean, message: String): String {
        val color = if (success) "#10B981" else "#EF4444"
        val title = if (success) "Berhasil Terhubung!" else "Gagal Pairing"
        return """
            <!DOCTYPE html>
            <html lang="id">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>$title</title>
              <style>
                body { font-family: system-ui, sans-serif; background: #0B0F17; color: #F1F5F9; display: flex; align-items: center; justify-content: center; min-height: 100vh; margin: 0; padding: 20px; }
                .card { max-width: 420px; background: #141B29; border: 1px solid $color; border-radius: 16px; padding: 24px; text-align: center; }
                h1 { color: $color; font-size: 22px; margin: 0 0 10px; }
                p { color: #CBD5E1; font-size: 14px; line-height: 1.5; }
                a { display: inline-block; margin-top: 16px; color: #22D3EE; text-decoration: none; font-weight: 600; }
              </style>
            </head>
            <body>
              <div class="card">
                <h1>$title</h1>
                <p>$message</p>
                ${if (!success) '<' + "a href=\"/\">Coba Lagi</a>" else ""}
              </div>
            </body>
            </html>
        """.trimIndent()
    }
}
