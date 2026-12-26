package com.elderlauncher.core.runtime

import com.elderlauncher.core.engine.CubiqJvmCommandBuilder
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.Closeable
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Embedded loopback-only (`127.0.0.1:0`) Yggdrasil server mirroring ZalithLauncher2 /
 * Cubiq-Launcher's `OfflineYggdrasilServer` mechanism so Minecraft Java clients can load real
 * skin (Classic/Slim) and cape PNG bytes over HTTP instead of relying on an unused local folder.
 *
 * Security invariants:
 * - Binds strictly to `127.0.0.1` on an ephemeral port (`0`).
 * - Validates texture hashes strictly against `^[a-f0-9]{16,64}$`.
 * - Never serves arbitrary files from disk; serves only in-memory active skin/cape PNG bytes.
 */
class OfflineYggdrasilServer(
    playerName: String,
    playerUuid: String,
    skinBytes: ByteArray?,
    private val isSlimModel: Boolean,
    capeBytes: ByteArray? = null
) : Closeable {

    private val cleanName = playerName.trim().ifBlank { "Player" }
    private val rawUuid = playerUuid.trim().ifBlank {
        CubiqJvmCommandBuilder.offlineUuidFor(cleanName)
    }
    private val dashedUuid: String = rawUuid
    private val unsignedUuid: String = rawUuid.replace("-", "").lowercase(Locale.ROOT)

    private val activeSkinBytes: ByteArray? = skinBytes?.takeIf { it.isNotEmpty() }?.copyOf()
    private val activeCapeBytes: ByteArray? = capeBytes?.takeIf { it.isNotEmpty() }?.copyOf()
    val skinHash: String? = activeSkinBytes?.let(::sha256Hex)
    val capeHash: String? = activeCapeBytes?.let(::sha256Hex)

    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null
    private val running = AtomicBoolean(false)

    val port: Int
        get() = serverSocket?.localPort ?: -1

    val baseUrl: String
        get() = if (port > 0) "http://127.0.0.1:$port" else ""

    fun start(): String {
        if (running.get() && port > 0) return baseUrl
        val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        running.set(true)
        val pool = Executors.newCachedThreadPool { r ->
            Thread(r, "ElderYggdrasil-${socket.localPort}").apply { isDaemon = true }
        }
        executor = pool
        pool.execute { acceptLoop(socket, pool) }
        return baseUrl
    }

    fun metadataJson(): String {
        val meta = JSONObject()
            .put("serverName", "ElderLauncher Local Yggdrasil")
            .put("implementationName", "OfflineYggdrasilServer")
            .put("implementationVersion", "1.0.0")
            .put("feature.non_email_login", true)
        val skinDomains = JSONArray()
            .put("127.0.0.1")
            .put("localhost")
        return JSONObject()
            .put("meta", meta)
            .put("skinDomains", skinDomains)
            .toString()
    }

    fun prefetchedMetaBase64(): String =
        Base64.getEncoder().encodeToString(metadataJson().toByteArray(StandardCharsets.UTF_8))

    fun profileJson(includeProperties: Boolean = true): String {
        val root = JSONObject()
            .put("id", unsignedUuid)
            .put("name", cleanName)
        if (includeProperties) {
            val textures = JSONObject()
            val urlBase = baseUrl
            if (skinHash != null && urlBase.isNotEmpty()) {
                val skinObj = JSONObject().put("url", "$urlBase/textures/skin/$skinHash.png")
                if (isSlimModel) {
                    skinObj.put("metadata", JSONObject().put("model", "slim"))
                }
                textures.put("SKIN", skinObj)
            }
            if (capeHash != null && urlBase.isNotEmpty()) {
                textures.put("CAPE", JSONObject().put("url", "$urlBase/textures/cape/$capeHash.png"))
            }
            val payload = JSONObject()
                .put("timestamp", System.currentTimeMillis())
                .put("profileId", unsignedUuid)
                .put("profileName", cleanName)
                .put("textures", textures)
                .toString()
            val encoded = Base64.getEncoder().encodeToString(payload.toByteArray(StandardCharsets.UTF_8))
            val prop = JSONObject()
                .put("name", "textures")
                .put("value", encoded)
            root.put("properties", JSONArray().put(prop))
        }
        return root.toString()
    }

    private fun acceptLoop(socket: ServerSocket, pool: ExecutorService) {
        while (running.get() && !socket.isClosed) {
            try {
                val client = socket.accept()
                pool.execute { handleClient(client) }
            } catch (_: SocketException) {
                break
            } catch (_: Throwable) {
                if (!running.get()) break
            }
        }
    }

    private fun handleClient(client: Socket) {
        client.use { sock ->
            runCatching {
                sock.soTimeout = 5_000
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), StandardCharsets.US_ASCII))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) return
                val method = parts[0].uppercase(Locale.ROOT)
                val rawPath = parts[1].substringBefore('?')

                var contentLength = 0
                while (true) {
                    val header = reader.readLine() ?: break
                    if (header.isEmpty()) break
                    if (header.startsWith("Content-Length:", ignoreCase = true)) {
                        contentLength = header.substringAfter(':').trim().toIntOrNull()?.coerceIn(0, 65_536) ?: 0
                    }
                }
                if (contentLength > 0) {
                    val drain = CharArray(contentLength)
                    var readTotal = 0
                    while (readTotal < contentLength) {
                        val n = reader.read(drain, readTotal, contentLength - readTotal)
                        if (n <= 0) break
                        readTotal += n
                    }
                }

                val out = BufferedOutputStream(sock.getOutputStream())
                route(method, rawPath, out)
                out.flush()
            }
        }
    }

    private fun route(method: String, rawPath: String, out: BufferedOutputStream) {
        val path = rawPath.replace(Regex("/+"), "/")
        when {
            path == "/" || path == "/status" -> {
                writeResponse(out, 200, "OK", "application/json; charset=utf-8", metadataJson().toByteArray(StandardCharsets.UTF_8))
            }
            method == "POST" && (path == "/api/profiles/minecraft" || path == "/minecraftservices/minecraft/profile/lookup/bulk/byname") -> {
                val arr = JSONArray().put(
                    JSONObject().put("id", unsignedUuid).put("name", cleanName)
                )
                writeResponse(out, 200, "OK", "application/json; charset=utf-8", arr.toString().toByteArray(StandardCharsets.UTF_8))
            }
            path.startsWith("/api/users/profiles/minecraft/") || path.startsWith("/minecraftservices/minecraft/profile/lookup/name/") -> {
                val obj = JSONObject().put("id", unsignedUuid).put("name", cleanName)
                writeResponse(out, 200, "OK", "application/json; charset=utf-8", obj.toString().toByteArray(StandardCharsets.UTF_8))
            }
            path.startsWith("/sessionserver/session/minecraft/profile/") -> {
                writeResponse(out, 200, "OK", "application/json; charset=utf-8", profileJson(includeProperties = true).toByteArray(StandardCharsets.UTF_8))
            }
            path == "/sessionserver/session/minecraft/hasJoined" -> {
                writeResponse(out, 200, "OK", "application/json; charset=utf-8", profileJson(includeProperties = true).toByteArray(StandardCharsets.UTF_8))
            }
            path == "/sessionserver/session/minecraft/join" -> {
                writeResponse(out, 204, "No Content", "text/plain", ByteArray(0))
            }
            path.startsWith("/textures/skin/") && path.endsWith(".png") -> {
                val requestedHash = path.removePrefix("/textures/skin/").removeSuffix(".png").lowercase(Locale.ROOT)
                if (HASH_REGEX.matches(requestedHash) && requestedHash == skinHash && activeSkinBytes != null) {
                    writeResponse(out, 200, "OK", "image/png", activeSkinBytes)
                } else {
                    writeResponse(out, 404, "Not Found", "text/plain", "Not Found".toByteArray(StandardCharsets.UTF_8))
                }
            }
            path.startsWith("/textures/cape/") && path.endsWith(".png") -> {
                val requestedHash = path.removePrefix("/textures/cape/").removeSuffix(".png").lowercase(Locale.ROOT)
                if (HASH_REGEX.matches(requestedHash) && requestedHash == capeHash && activeCapeBytes != null) {
                    writeResponse(out, 200, "OK", "image/png", activeCapeBytes)
                } else {
                    writeResponse(out, 404, "Not Found", "text/plain", "Not Found".toByteArray(StandardCharsets.UTF_8))
                }
            }
            path == "/minecraftservices/minecraft/profile" -> {
                writeResponse(out, 200, "OK", "application/json; charset=utf-8", profileJson(includeProperties = true).toByteArray(StandardCharsets.UTF_8))
            }
            else -> {
                writeResponse(out, 404, "Not Found", "application/json; charset=utf-8", """{"error":"Not Found","path":"${path.replace("\"", "")}"}""".toByteArray(StandardCharsets.UTF_8))
            }
        }
    }

    private fun writeResponse(
        out: BufferedOutputStream,
        status: Int,
        reason: String,
        contentType: String,
        body: ByteArray
    ) {
        val headers = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }.toByteArray(StandardCharsets.US_ASCII)
        out.write(headers)
        if (body.isNotEmpty()) out.write(body)
    }

    override fun close() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { executor?.shutdownNow() }
        executor = null
    }

    companion object {
        private val HASH_REGEX = Regex("^[a-f0-9]{16,64}$")

        private fun sha256Hex(bytes: ByteArray): String {
            val md = MessageDigest.getInstance("SHA-256")
            return md.digest(bytes).joinToString("") { "%02x".format(it) }
        }

        /**
         * Searches local launcher directories for `authlib-injector.jar` (optional agent used by
         * ZalithLauncher2 / Cubiq-Launcher to intercept vanilla Yggdrasil requests cleanly).
         */
        fun findAuthlibInjectorJar(searchDirs: List<File>): File? {
            val candidates = listOf(
                "authlib-injector.jar",
                "libraries/moe/yushi/authlibinjector/authlib-injector.jar",
                "elder_cosmetics/authlib-injector.jar",
                "components/authlib-injector.jar",
                "components/auth_libs/authlib-injector.jar"
            )
            searchDirs.forEach { dir ->
                if (!dir.isDirectory) return@forEach
                candidates.forEach { rel ->
                    val f = File(dir, rel)
                    if (f.isFile && f.length() > 0L) return f
                }
                dir.listFiles().orEmpty().firstOrNull { f ->
                    f.isFile && f.name.startsWith("authlib-injector", ignoreCase = true) &&
                        f.name.endsWith(".jar", ignoreCase = true) && f.length() > 0L
                }?.let { return it }
            }
            return null
        }
    }
}
