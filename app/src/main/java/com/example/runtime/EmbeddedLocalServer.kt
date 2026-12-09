package com.example.runtime

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class EmbeddedLocalServer(
    private val workspaceDir: File,
    private val mainFileName: String,
    private val appName: String,
    private val port: Int,
    private val logManager: HiddenLogManager
) {
    private var serverSocket: ServerSocket? = null
    private var scope: CoroutineScope? = null
    private var acceptJob: Job? = null

    private val extractedRoutes = mutableMapOf<String, String>()

    fun start() {
        stop()
        parseMainPyRoutes()

        val localScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = localScope

        val socket = ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        logManager.log("SERVER", "Embedded localhost server bound to http://127.0.0.1:$port")

        acceptJob = localScope.launch {
            while (isActive && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    launch { handleClient(client) }
                } catch (e: Exception) {
                    if (isActive && !socket.isClosed) {
                        logManager.log("SERVER", "Accept error: ${e.message}")
                    }
                }
            }
        }
    }

    fun stop() {
        runCatching { acceptJob?.cancel() }
        runCatching { serverSocket?.close() }
        runCatching { scope?.cancel() }
        acceptJob = null
        serverSocket = null
        scope = null
    }

    private fun parseMainPyRoutes() {
        extractedRoutes.clear()
        val mainFile = File(workspaceDir, mainFileName)
        if (!mainFile.exists()) return
        runCatching {
            val content = mainFile.readText()
            val routeRegex = Regex(
                """@(?:app|router|bp)\.(?:route|get)\(\s*["']([^"']+)["'][^)]*\)\s*(?:async\s+)?def\s+[A-Za-z0-9_]+\([^)]*\)\s*:\s*[\s\S]*?return\s+(?:jsonify\(([^)]+)\)|["']{1,3}([\s\S]*?)["']{1,3})"""
            )
            routeRegex.findAll(content).forEach { match ->
                val path = match.groupValues[1].ifBlank { "/" }
                val jsonBody = match.groupValues[2]
                val literalBody = match.groupValues[3]
                val body = when {
                    literalBody.isNotBlank() -> literalBody
                    jsonBody.isNotBlank() -> jsonBody
                    else -> ""
                }
                if (body.isNotBlank()) {
                    extractedRoutes[path] = body
                }
            }
            logManager.log("PYTHON", "Parsed ${extractedRoutes.size} route handlers from $mainFileName")
        }
    }

    private fun handleClient(client: Socket) {
        client.use { sock ->
            sock.soTimeout = 5000
            val reader = BufferedReader(InputStreamReader(BufferedInputStream(sock.getInputStream()), StandardCharsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return

            val method = parts[0].uppercase()
            val rawTarget = parts[1]
            val pathOnly = URLDecoder.decode(rawTarget.substringBefore("?"), "UTF-8")

            // Drain headers
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
            }

            logManager.log("HTTP", "$method $pathOnly")

            val out = sock.getOutputStream()
            when {
                pathOnly == "/api/status" -> {
                    val json = buildStatusJson()
                    writeResponse(out, 200, "OK", "application/json; charset=utf-8", json.toByteArray(StandardCharsets.UTF_8))
                }
                pathOnly == "/" || pathOnly == "/index.html" -> {
                    val staticIndex = findFirstExistingFile(
                        listOf("templates/index.html", "index.html", "public/index.html", "static/index.html")
                    )
                    if (staticIndex != null) {
                        writeResponse(out, 200, "OK", "text/html; charset=utf-8", staticIndex.readBytes())
                    } else {
                        val routeHtml = extractedRoutes["/"]
                        if (routeHtml != null && routeHtml.contains("<html", ignoreCase = true)) {
                            writeResponse(out, 200, "OK", "text/html; charset=utf-8", routeHtml.toByteArray(StandardCharsets.UTF_8))
                        } else {
                            val dashboard = buildWorkspaceWebHtml()
                            writeResponse(out, 200, "OK", "text/html; charset=utf-8", dashboard.toByteArray(StandardCharsets.UTF_8))
                        }
                    }
                }
                extractedRoutes.containsKey(pathOnly) -> {
                    val payload = extractedRoutes[pathOnly].orEmpty()
                    val contentType = if (payload.trimStart().startsWith("{") || payload.trimStart().startsWith("[")) {
                        "application/json; charset=utf-8"
                    } else {
                        "text/html; charset=utf-8"
                    }
                    writeResponse(out, 200, "OK", contentType, payload.toByteArray(StandardCharsets.UTF_8))
                }
                else -> {
                    val relPath = pathOnly.removePrefix("/")
                    val candidate = resolveSafeWorkspaceFile(relPath)
                        ?: resolveSafeWorkspaceFile("static/$relPath")
                        ?: resolveSafeWorkspaceFile("templates/$relPath")
                        ?: resolveSafeWorkspaceFile("public/$relPath")

                    if (candidate != null && candidate.isFile) {
                        writeResponse(out, 200, "OK", guessContentType(candidate.name), candidate.readBytes())
                    } else {
                        val notFound = "<html><body style='background:#050508;color:#fff;font-family:sans-serif;padding:32px'><h2>404 - Route Not Found</h2><p>$pathOnly</p><a href='/' style='color:#00F0FF'>Return Home</a></body></html>"
                        writeResponse(out, 404, "Not Found", "text/html; charset=utf-8", notFound.toByteArray(StandardCharsets.UTF_8))
                    }
                }
            }
        }
    }

    private fun resolveSafeWorkspaceFile(relativePath: String): File? {
        if (relativePath.isBlank()) return null
        val target = File(workspaceDir, relativePath)
        val canonicalBase = workspaceDir.canonicalPath
        val canonicalTarget = target.canonicalPath
        return if (canonicalTarget.startsWith(canonicalBase + File.separator) && target.exists()) {
            target
        } else {
            null
        }
    }

    private fun findFirstExistingFile(paths: List<String>): File? {
        return paths.mapNotNull { resolveSafeWorkspaceFile(it) }.firstOrNull { it.isFile }
    }

    private fun buildStatusJson(): String {
        val mainExists = File(workspaceDir, mainFileName).exists()
        val reqFile = File(workspaceDir, "requirements.txt")
        val reqs = if (reqFile.exists()) {
            reqFile.readLines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("#") }
        } else {
            emptyList()
        }
        val files = workspaceDir.listFiles()?.map { it.name }?.sorted().orEmpty()
        return JSONObject().apply {
            put("app", appName)
            put("status", "RUNNING")
            put("port", port)
            put("entrypoint", mainFileName)
            put("entrypointPresent", mainExists)
            put("requirements", JSONArray(reqs))
            put("files", JSONArray(files))
            put("routes", JSONArray(extractedRoutes.keys.toList()))
        }.toString()
    }

    private fun buildWorkspaceWebHtml(): String {
        val mainExists = File(workspaceDir, mainFileName).exists()
        val reqFile = File(workspaceDir, "requirements.txt")
        val reqCount = if (reqFile.exists()) {
            reqFile.readLines().count { it.trim().isNotBlank() && !it.startsWith("#") }
        } else 0
        val fileList = workspaceDir.listFiles()
            ?.filter { !it.name.startsWith(".") }
            ?.sortedBy { it.name }
            ?.joinToString("") { f ->
                val tag = if (f.isDirectory) "DIR" else "${f.length()} B"
                "<div class='row'><span>${escapeHtml(f.name)}</span><span class='pill'>$tag</span></div>"
            } ?: "<div class='row'><span>No synced project files yet</span><span class='pill'>READY</span></div>"

        val routeLinks = if (extractedRoutes.isEmpty()) {
            "<div class='row'><span>/api/status</span><a class='btn' href='/api/status'>TEST</a></div>"
        } else {
            extractedRoutes.keys.joinToString("") { r ->
                "<div class='row'><span>${escapeHtml(r)}</span><a class='btn' href='${escapeHtml(r)}'>OPEN</a></div>"
            } + "<div class='row'><span>/api/status</span><a class='btn' href='/api/status'>JSON</a></div>"
        }

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>${escapeHtml(appName)} - Localhost</title>
              <style>
                * { box-sizing: border-box; }
                body {
                  margin: 0; padding: 20px; background: #040508; color: #f4f7ff;
                  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
                }
                .card {
                  background: #0c0e16; border: 1px solid #00f0ff55; border-radius: 16px;
                  padding: 18px; margin-bottom: 16px; box-shadow: 0 0 24px rgba(0,240,255,0.08);
                }
                h1 { margin: 0 0 6px; font-size: 20px; letter-spacing: 1px; color: #ffffff; }
                .sub { color: #00ff87; font-size: 13px; font-weight: 600; }
                h2 { margin: 0 0 12px; font-size: 14px; text-transform: uppercase; letter-spacing: 1.2px; color: #00f0ff; }
                .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-top: 12px; }
                .stat { background: #131624; padding: 12px; border-radius: 12px; border: 1px solid #ffffff15; }
                .stat-label { font-size: 11px; color: #8c95b2; text-transform: uppercase; }
                .stat-val { font-size: 15px; font-weight: 700; margin-top: 4px; color: #fff; }
                .row { display: flex; justify-content: space-between; align-items: center; padding: 10px 0; border-bottom: 1px solid #ffffff12; font-size: 14px; }
                .row:last-child { border-bottom: none; }
                .pill { font-size: 11px; padding: 3px 8px; border-radius: 999px; background: #1b2136; color: #00f0ff; }
                .btn { text-decoration: none; font-size: 12px; font-weight: 700; color: #00ff87; border: 1px solid #00ff87; padding: 4px 10px; border-radius: 8px; }
              </style>
            </head>
            <body>
              <div class="card">
                <h1>${escapeHtml(appName)}</h1>
                <div class="sub">&#9679; Localhost Active on 127.0.0.1:$port</div>
                <div class="grid">
                  <div class="stat">
                    <div class="stat-label">Entrypoint</div>
                    <div class="stat-val">${escapeHtml(mainFileName)} (${if (mainExists) "Loaded" else "Standby"})</div>
                  </div>
                  <div class="stat">
                    <div class="stat-label">Dependencies</div>
                    <div class="stat-val">$reqCount Packages</div>
                  </div>
                </div>
              </div>
              <div class="card">
                <h2>Endpoints</h2>
                $routeLinks
              </div>
              <div class="card">
                <h2>Workspace Files</h2>
                $fileList
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun writeResponse(out: OutputStream, code: Int, reason: String, contentType: String, body: ByteArray) {
        val headers = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(StandardCharsets.US_ASCII))
        out.write(body)
        out.flush()
    }

    private fun guessContentType(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase()) {
            "html", "htm" -> "text/html; charset=utf-8"
            "css" -> "text/css; charset=utf-8"
            "js" -> "application/javascript; charset=utf-8"
            "json" -> "application/json; charset=utf-8"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "svg" -> "image/svg+xml"
            "ico" -> "image/x-icon"
            else -> "application/octet-stream"
        }
    }
}
