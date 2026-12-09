package com.example.runtime

import android.content.Context
import com.example.data.AdminPrefsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

sealed class SyncResult {
    data class Success(val message: String) : SyncResult()
    data class Error(val reason: String) : SyncResult()
}

data class GitHubRepoSpec(
    val owner: String,
    val repo: String,
    val branch: String?
)

class GitHubRepoManager(
    private val context: Context,
    private val prefsRepo: AdminPrefsRepository,
    private val logManager: HiddenLogManager
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun getWorkspaceDir(): File = File(context.filesDir, AdminPrefsRepository.WORKSPACE_DIR)

    suspend fun installOrUpdate(repoUrl: String): SyncResult = withContext(Dispatchers.IO) {
        val trimmedUrl = repoUrl.trim()
        if (trimmedUrl.isBlank()) {
            logManager.log("GIT", "Install aborted: GitHub Repo URL is blank.")
            return@withContext SyncResult.Error("GitHub Repo URL not configured.")
        }

        val spec = parseGitHubUrl(trimmedUrl)
        if (spec == null) {
            logManager.log("GIT", "Invalid GitHub URL format: $trimmedUrl")
            return@withContext SyncResult.Error("Invalid GitHub URL.")
        }

        val alreadyInstalled = prefsRepo.isProjectInstalled(context) &&
            prefsRepo.getInstalledRepoUrl().equals(trimmedUrl, ignoreCase = true)

        return@withContext try {
            val branch = spec.branch ?: fetchDefaultBranch(spec.owner, spec.repo)
            val latestSha = fetchLatestCommitSha(spec.owner, spec.repo, branch)
            val currentSha = prefsRepo.getInstalledCommitSha()

            if (alreadyInstalled && latestSha.isNotBlank() && latestSha == currentSha) {
                logManager.log("GIT", "git pull -> Already up to date ($latestSha) on branch $branch.")
                installRequirementsSilently()
                SyncResult.Success("Up to date")
            } else {
                val action = if (alreadyInstalled) "git pull" else "git clone"
                logManager.log("GIT", "$action started for ${spec.owner}/${spec.repo} (branch=$branch)")

                val archiveUrl = "https://codeload.github.com/${spec.owner}/${spec.repo}/zip/refs/heads/$branch"
                downloadAndExtractZip(archiveUrl)

                prefsRepo.markProjectInstalled(latestSha.ifBlank { "synced-${System.currentTimeMillis()}" }, trimmedUrl)
                logManager.log("GIT", "$action completed successfully (commit=${latestSha.ifBlank { "unknown" }})")

                installRequirementsSilently()
                SyncResult.Success(if (alreadyInstalled) "Updated" else "Installed")
            }
        } catch (e: Exception) {
            logManager.log("GIT", "Sync failed: ${e.javaClass.simpleName}: ${e.message}")
            SyncResult.Error("Sync failed. Check connection or repo URL.")
        }
    }

    private fun fetchDefaultBranch(owner: String, repo: String): String {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$owner/$repo")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "SIF4T-X-DIABLO-Runner")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                logManager.log("GIT", "Repo metadata HTTP ${resp.code}, falling back to main branch.")
                return "main"
            }
            val body = resp.body?.string().orEmpty()
            val json = JSONObject(body)
            return json.optString("default_branch", "main").ifBlank { "main" }
        }
    }

    private fun fetchLatestCommitSha(owner: String, repo: String, branch: String): String {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$owner/$repo/commits/$branch")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "SIF4T-X-DIABLO-Runner")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val json = JSONObject(resp.body?.string().orEmpty())
                json.optString("sha", "")
            }
        }.getOrDefault("")
    }

    private fun downloadAndExtractZip(zipUrl: String) {
        val workspaceDir = getWorkspaceDir()
        val stagingDir = File(context.filesDir, "workspace_staging")
        if (stagingDir.exists()) stagingDir.deleteRecursively()
        stagingDir.mkdirs()

        val req = Request.Builder()
            .url(zipUrl)
            .header("User-Agent", "SIF4T-X-DIABLO-Runner")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("GitHub archive HTTP ${resp.code}")
            }
            val bodyStream = resp.body?.byteStream() ?: throw IllegalStateException("Empty archive stream")
            var extractedCount = 0

            ZipInputStream(BufferedInputStream(bodyStream)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val normalizedName = entry.name.substringAfter('/', "")
                    if (normalizedName.isNotBlank()) {
                        val outFile = File(stagingDir, normalizedName)
                        val canonicalStaging = stagingDir.canonicalPath
                        val canonicalOut = outFile.canonicalPath
                        if (!canonicalOut.startsWith(canonicalStaging + File.separator)) {
                            throw SecurityException("Blocked unsafe zip path traversal: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                zis.copyTo(fos)
                            }
                            extractedCount++
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            logManager.log("GIT", "Extracted $extractedCount project files into workspace.")
        }

        if (workspaceDir.exists()) workspaceDir.deleteRecursively()
        if (!stagingDir.renameTo(workspaceDir)) {
            stagingDir.copyRecursively(workspaceDir, overwrite = true)
            stagingDir.deleteRecursively()
        }
    }

    private fun installRequirementsSilently() {
        val workspaceDir = getWorkspaceDir()
        val reqFile = File(workspaceDir, "requirements.txt")
        if (!reqFile.exists()) {
            logManager.log("PIP", "No requirements.txt found; skipping pip install.")
            return
        }
        val lines = reqFile.readLines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }

        logManager.log("PIP", "Processing requirements.txt (${lines.size} packages): ${lines.joinToString(", ")}")

        // If native pip/python3 is available on device, execute silently into hidden log
        val pythonBin = findSystemPythonBinary()
        if (pythonBin != null) {
            runCatching {
                val proc = ProcessBuilder(pythonBin, "-m", "pip", "install", "-r", reqFile.absolutePath, "--quiet")
                    .directory(workspaceDir)
                    .redirectErrorStream(true)
                    .start()
                val output = proc.inputStream.bufferedReader().readText()
                val exit = proc.waitFor()
                logManager.log("PIP", "pip install exited ($exit): $output")
            }.onFailure { err ->
                logManager.log("PIP", "System pip execution skipped: ${err.message}")
            }
        } else {
            // Record resolved requirements manifest in internal workspace cache for embedded runtime
            val cacheDir = File(workspaceDir, ".venv_meta")
            if (!cacheDir.exists()) cacheDir.mkdirs()
            File(cacheDir, "installed_requirements.txt").writeText(lines.joinToString("\n"))
            logManager.log("PIP", "Prepared ${lines.size} requirement specs for embedded runtime.")
        }
    }

    private fun findSystemPythonBinary(): String? {
        val candidates = listOf(
            File(context.applicationInfo.nativeLibraryDir, "libpython3.so").absolutePath,
            "/data/data/com.termux/files/usr/bin/python3",
            "/system/bin/python3",
            "/usr/bin/python3"
        )
        return candidates.firstOrNull { path ->
            val f = File(path)
            f.exists() && f.canExecute()
        }
    }

    companion object {
        fun parseGitHubUrl(rawUrl: String): GitHubRepoSpec? {
            val cleaned = rawUrl.trim()
                .removeSuffix("/")
                .removeSuffix(".git")

            val regex = Regex("""^https?://(?:www\.)?github\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)(?:/tree/([A-Za-z0-9_./-]+))?.*$""")
            val match = regex.matchEntire(cleaned) ?: return null
            val owner = match.groupValues[1]
            val repo = match.groupValues[2]
            val branch = match.groupValues[3].takeIf { it.isNotBlank() }
            return GitHubRepoSpec(owner, repo, branch)
        }
    }
}
