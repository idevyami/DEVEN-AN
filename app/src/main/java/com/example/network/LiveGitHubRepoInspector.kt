package com.example.network

import android.util.Base64
import android.util.Log
import com.example.models.GitHubFileNode
import com.example.models.GitHubLiveInboxItem
import com.example.models.GitHubPullRequestDiffFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val GH_TAG = "LiveGitHubInspector"
private const val MAX_FILE_PREVIEW_CHARS = 36_000

data class GitHubLiveRepoSnapshot(
    val repoSlug: String,
    val branch: String,
    val httpStatus: Int,
    val primaryLanguage: String,
    val starsCount: Int,
    val openIssuesCount: Int,
    val defaultBranch: String,
    val rootEntries: List<String>,
    val latestCommitSha: String,
    val latestCommitMessage: String,
    val totalFilesCount: Int,
    val sourceFilesCount: Int,
    val estimatedBytes: Long,
    val latencyMs: Long,
    val rootNodes: List<GitHubFileNode> = emptyList()
)

data class GitHubLiveFileContent(
    val repoSlug: String,
    val branch: String,
    val path: String,
    val content: String,
    val sizeBytes: Long,
    val sha: String,
    val isTruncated: Boolean,
    val latencyMs: Long
)

data class GitHubLiveCreatedItem(
    val kind: String, // "ISSUE" or "PR"
    val number: Int,
    val title: String,
    val htmlUrl: String,
    val stateLabel: String,
    val repoSlug: String,
    val latencyMs: Long
)

interface GitHubRepoInspectorClient {
    suspend fun inspectRepository(
        repoSlug: String,
        branch: String,
        isPersian: Boolean
    ): Result<GitHubLiveRepoSnapshot>

    suspend fun inspectRepositoryWithToken(
        repoSlug: String,
        branch: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<GitHubLiveRepoSnapshot> = inspectRepository(repoSlug, branch, isPersian)

    suspend fun listDirectory(
        repoSlug: String,
        branch: String,
        path: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<List<GitHubFileNode>> = Result.failure(
        UnsupportedOperationException("listDirectory not implemented by this client")
    )

    suspend fun fetchFileContent(
        repoSlug: String,
        branch: String,
        filePath: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<GitHubLiveFileContent> = Result.failure(
        UnsupportedOperationException("fetchFileContent not implemented by this client")
    )

    suspend fun listBranches(
        repoSlug: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<List<String>> = Result.failure(
        UnsupportedOperationException("listBranches not implemented by this client")
    )

    suspend fun createIssue(
        repoSlug: String,
        title: String,
        body: String,
        labels: List<String>,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<GitHubLiveCreatedItem> = Result.failure(
        UnsupportedOperationException("createIssue not implemented by this client")
    )

    suspend fun createPullRequest(
        repoSlug: String,
        title: String,
        body: String,
        headBranch: String,
        baseBranch: String,
        isDraft: Boolean,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<GitHubLiveCreatedItem> = Result.failure(
        UnsupportedOperationException("createPullRequest not implemented by this client")
    )

    suspend fun listOpenPullRequestsAndIssues(
        repoSlug: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<List<GitHubLiveInboxItem>> = Result.failure(
        UnsupportedOperationException("listOpenPullRequestsAndIssues not implemented by this client")
    )

    suspend fun fetchPullRequestDiffFiles(
        repoSlug: String,
        prNumber: Int,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<List<GitHubPullRequestDiffFile>> = Result.failure(
        UnsupportedOperationException("fetchPullRequestDiffFiles not implemented by this client")
    )

    suspend fun postIssueOrPrComment(
        repoSlug: String,
        issueNumber: Int,
        body: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<GitHubLiveCreatedItem> = Result.failure(
        UnsupportedOperationException("postIssueOrPrComment not implemented by this client")
    )
}

/**
 * Asynchronous live GitHub REST API v3 client executing strictly on Dispatchers.IO.
 * Fetches real repository metadata, navigable directory trees, raw UTF-8 file contents,
 * and latest commit SHA. Supports optional in-memory Personal Access Token (PAT) for
 * private repositories and higher API rate limits, returning explicit errors on failure.
 */
class RealGitHubRestApiClient : GitHubRepoInspectorClient {

    override suspend fun inspectRepository(
        repoSlug: String,
        branch: String,
        isPersian: Boolean
    ): Result<GitHubLiveRepoSnapshot> = inspectRepositoryWithToken(
        repoSlug = repoSlug,
        branch = branch,
        sessionPat = null,
        isPersian = isPersian
    )

    override suspend fun inspectRepositoryWithToken(
        repoSlug: String,
        branch: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<GitHubLiveRepoSnapshot> = withContext(Dispatchers.IO) {
        val startedMs = System.currentTimeMillis()
        val cleanSlug = normalizeSlug(repoSlug)
        if (!isValidRepoSlug(cleanSlug)) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "فرمت نام مخزن نامعتبر است. مثال صحیح: google/gson"
                    else "Invalid GitHub repository format. Use owner/repo (e.g., google/gson)."
                )
            )
        }
        val requestedBranch = branch.trim()

        try {
            val metaResp = httpGet("https://api.github.com/repos/$cleanSlug", sessionPat)
            if (metaResp.code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(formatHttpError(metaResp.code, cleanSlug, requestedBranch, isPersian))
                )
            }
            val metaJson = JSONObject(metaResp.body)
            val defaultBranch = metaJson.optString("default_branch", "main").ifBlank { "main" }
            val effectiveBranch = requestedBranch.ifBlank { defaultBranch }
            val primaryLanguage = metaJson.optString("language").takeIf { it.isNotBlank() && it != "null" } ?: "Multi-Lang"
            val starsCount = metaJson.optInt("stargazers_count", 0)
            val openIssuesCount = metaJson.optInt("open_issues_count", 0)

            val encodedRef = URLEncoder.encode(effectiveBranch, "UTF-8")
            val contentsResp = httpGet("https://api.github.com/repos/$cleanSlug/contents?ref=$encodedRef", sessionPat)
            if (contentsResp.code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(formatHttpError(contentsResp.code, cleanSlug, effectiveBranch, isPersian))
                )
            }
            val contentsArr = JSONArray(contentsResp.body)
            val entries = mutableListOf<String>()
            val nodes = mutableListOf<GitHubFileNode>()
            var totalBytes = 0L
            var sourceFiles = 0
            var firstItemSha = ""
            for (i in 0 until contentsArr.length()) {
                val item = contentsArr.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                val path = item.optString("path").trim().ifBlank { name }
                val type = item.optString("type").trim().ifBlank { "file" }
                val size = item.optLong("size", 0L)
                val sha = item.optString("sha").take(12)
                if (name.isNotBlank()) {
                    entries.add(if (type == "dir") "$name/" else name)
                    nodes.add(
                        GitHubFileNode(
                            name = name,
                            path = path,
                            type = type,
                            sizeBytes = size,
                            sha = sha
                        )
                    )
                }
                if (firstItemSha.isBlank()) {
                    firstItemSha = sha.take(10)
                }
                totalBytes += size
                if (isCodeFileName(name)) {
                    sourceFiles++
                }
            }

            var latestSha = firstItemSha.ifBlank { "unknown" }
            var latestCommitMsg = ""
            runCatching {
                val commitResp = httpGet("https://api.github.com/repos/$cleanSlug/commits/$encodedRef", sessionPat)
                if (commitResp.code in 200..299) {
                    val commitJson = JSONObject(commitResp.body)
                    val sha = commitJson.optString("sha").take(10)
                    if (sha.isNotBlank()) latestSha = sha
                    latestCommitMsg = commitJson.optJSONObject("commit")
                        ?.optString("message")
                        ?.lineSequence()
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                        .take(120)
                }
            }

            val sortedNodes = nodes.sortedWith(compareByDescending<GitHubFileNode> { it.isDirectory }.thenBy { it.name.lowercase() })
            val latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
            Result.success(
                GitHubLiveRepoSnapshot(
                    repoSlug = cleanSlug,
                    branch = effectiveBranch,
                    httpStatus = contentsResp.code,
                    primaryLanguage = primaryLanguage,
                    starsCount = starsCount,
                    openIssuesCount = openIssuesCount,
                    defaultBranch = defaultBranch,
                    rootEntries = entries.take(24),
                    latestCommitSha = latestSha,
                    latestCommitMessage = latestCommitMsg,
                    totalFilesCount = contentsArr.length(),
                    sourceFilesCount = sourceFiles,
                    estimatedBytes = totalBytes,
                    latencyMs = latencyMs,
                    rootNodes = sortedNodes
                )
            )
        } catch (e: Exception) {
            Log.w(GH_TAG, "Live GitHub inspection failed for $cleanSlug@$requestedBranch: ${e.message}")
            Result.failure(
                IllegalStateException(
                    if (isPersian) {
                        "اتصال زنده به GitHub API v3 برای «$cleanSlug» برقرار نشد (${e.localizedMessage ?: "خطای شبکه"}). اتصال اینترنت را بررسی کنید و دوباره تلاش کنید."
                    } else {
                        "Failed to reach live GitHub API v3 for '$cleanSlug' (${e.localizedMessage ?: "Network error"}). Check connectivity and retry."
                    }
                )
            )
        }
    }

    override suspend fun listDirectory(
        repoSlug: String,
        branch: String,
        path: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<List<GitHubFileNode>> = withContext(Dispatchers.IO) {
        val cleanSlug = normalizeSlug(repoSlug)
        if (!isValidRepoSlug(cleanSlug)) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "نام مخزن نامعتبر است (مثال: owner/repo)."
                    else "Invalid repository slug (use owner/repo)."
                )
            )
        }
        val cleanPath = path.trim().trim('/')
        val encodedPath = cleanPath.split("/").filter { it.isNotBlank() }
            .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val encodedRef = URLEncoder.encode(branch.trim().ifBlank { "main" }, "UTF-8")
        val endpoint = if (encodedPath.isBlank()) {
            "https://api.github.com/repos/$cleanSlug/contents?ref=$encodedRef"
        } else {
            "https://api.github.com/repos/$cleanSlug/contents/$encodedPath?ref=$encodedRef"
        }
        try {
            val resp = httpGet(endpoint, sessionPat)
            if (resp.code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(formatHttpError(resp.code, cleanSlug, branch, isPersian))
                )
            }
            val arr = JSONArray(resp.body)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    add(
                        GitHubFileNode(
                            name = name,
                            path = obj.optString("path").trim().ifBlank { name },
                            type = obj.optString("type").trim().ifBlank { "file" },
                            sizeBytes = obj.optLong("size", 0L),
                            sha = obj.optString("sha").take(12)
                        )
                    )
                }
            }.sortedWith(compareByDescending<GitHubFileNode> { it.isDirectory }.thenBy { it.name.lowercase() })
            Result.success(list)
        } catch (e: Exception) {
            Log.w(GH_TAG, "listDirectory failed for $cleanSlug/$cleanPath: ${e.message}")
            Result.failure(
                IllegalStateException(
                    if (isPersian) "بارگذاری پوشه «${cleanPath.ifBlank { "/" }}» ناموفق بود: ${e.localizedMessage ?: "خطای شبکه"}"
                    else "Failed to load directory '${cleanPath.ifBlank { "/" }}': ${e.localizedMessage ?: "Network error"}"
                )
            )
        }
    }

    override suspend fun fetchFileContent(
        repoSlug: String,
        branch: String,
        filePath: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<GitHubLiveFileContent> = withContext(Dispatchers.IO) {
        val startedMs = System.currentTimeMillis()
        val cleanSlug = normalizeSlug(repoSlug)
        val cleanPath = filePath.trim().trim('/')
        if (!isValidRepoSlug(cleanSlug) || cleanPath.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "مسیر فایل یا مخزن نامعتبر است."
                    else "Invalid repository or file path."
                )
            )
        }
        val encodedPath = cleanPath.split("/").filter { it.isNotBlank() }
            .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val encodedRef = URLEncoder.encode(branch.trim().ifBlank { "main" }, "UTF-8")
        val endpoint = "https://api.github.com/repos/$cleanSlug/contents/$encodedPath?ref=$encodedRef"

        try {
            val resp = httpGet(endpoint, sessionPat)
            if (resp.code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(formatHttpError(resp.code, cleanSlug, branch, isPersian))
                )
            }
            val json = JSONObject(resp.body)
            val encoding = json.optString("encoding").trim()
            val rawContent = json.optString("content")
            val sizeBytes = json.optLong("size", 0L)
            val sha = json.optString("sha").take(12)
            val decodedText = if (encoding.equals("base64", ignoreCase = true) && rawContent.isNotBlank()) {
                val cleanedBase64 = rawContent.replace("\n", "").replace("\r", "")
                val bytes = runCatching { Base64.decode(cleanedBase64, Base64.DEFAULT) }
                    .getOrElse { java.util.Base64.getDecoder().decode(cleanedBase64) }
                if (looksBinary(bytes)) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            if (isPersian) "فایل «$cleanPath» باینری است و قابل نمایش متنی نیست."
                            else "File '$cleanPath' is binary and cannot be previewed as text."
                        )
                    )
                }
                String(bytes, Charsets.UTF_8)
            } else {
                rawContent
            }

            val truncated = decodedText.length > MAX_FILE_PREVIEW_CHARS
            val finalContent = if (truncated) decodedText.take(MAX_FILE_PREVIEW_CHARS) else decodedText
            val latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)

            Result.success(
                GitHubLiveFileContent(
                    repoSlug = cleanSlug,
                    branch = branch.trim().ifBlank { "main" },
                    path = cleanPath,
                    content = finalContent,
                    sizeBytes = sizeBytes.coerceAtLeast(decodedText.toByteArray().size.toLong()),
                    sha = sha,
                    isTruncated = truncated,
                    latencyMs = latencyMs
                )
            )
        } catch (e: Exception) {
            Log.w(GH_TAG, "fetchFileContent failed for $cleanSlug/$cleanPath: ${e.message}")
            Result.failure(
                IllegalStateException(
                    if (isPersian) "خواندن فایل «$cleanPath» از GitHub ناموفق بود: ${e.localizedMessage ?: "خطای شبکه"}"
                    else "Failed to read file '$cleanPath' from GitHub: ${e.localizedMessage ?: "Network error"}"
                )
            )
        }
    }

    override suspend fun listBranches(
        repoSlug: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        val cleanSlug = normalizeSlug(repoSlug)
        if (!isValidRepoSlug(cleanSlug)) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "نام مخزن نامعتبر است (مثال: owner/repo)."
                    else "Invalid repository slug (use owner/repo)."
                )
            )
        }
        try {
            val resp = httpGet("https://api.github.com/repos/$cleanSlug/branches?per_page=30", sessionPat)
            if (resp.code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(formatWriteHttpError(resp.code, resp.body, cleanSlug, isPersian))
                )
            }
            val arr = JSONArray(resp.body)
            val names = buildList {
                for (i in 0 until arr.length()) {
                    val name = arr.optJSONObject(i)?.optString("name")?.trim().orEmpty()
                    if (name.isNotBlank()) add(name)
                }
            }
            Result.success(names)
        } catch (e: Exception) {
            Log.w(GH_TAG, "listBranches failed for $cleanSlug: ${e.message}")
            Result.failure(
                IllegalStateException(
                    if (isPersian) "خواندن فهرست شاخه‌های مخزن ناموفق بود: ${e.localizedMessage ?: "خطای شبکه"}"
                    else "Failed to fetch repository branches: ${e.localizedMessage ?: "Network error"}"
                )
            )
        }
    }

    override suspend fun createIssue(
        repoSlug: String,
        title: String,
        body: String,
        labels: List<String>,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<GitHubLiveCreatedItem> = withContext(Dispatchers.IO) {
        val startedMs = System.currentTimeMillis()
        val cleanSlug = normalizeSlug(repoSlug)
        val cleanPat = sessionPat?.trim().orEmpty()
        val cleanTitle = title.trim()
        if (!isValidRepoSlug(cleanSlug)) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "نام مخزن نامعتبر است (مثال: owner/repo)."
                    else "Invalid repository slug (use owner/repo)."
                )
            )
        }
        if (cleanPat.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException(
                    if (isPersian) "برای ساخت واقعی Issue روی GitHub، ابتدا توکن موقت (PAT با دسترسی repo/public_repo) را وارد کنید."
                    else "A RAM-only GitHub PAT (with repo/public_repo scope) is required to create a live Issue."
                )
            )
        }
        if (cleanTitle.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "عنوان Issue نمی‌تواند خالی باشد."
                    else "Issue title cannot be empty."
                )
            )
        }

        val payload = JSONObject().apply {
            put("title", cleanTitle.take(240))
            if (body.isNotBlank()) put("body", body.trim().take(12_000))
            val cleanLabels = labels.map { it.trim() }.filter { it.isNotBlank() }.take(8)
            if (cleanLabels.isNotEmpty()) put("labels", JSONArray(cleanLabels))
        }

        try {
            val resp = httpPostJson("https://api.github.com/repos/$cleanSlug/issues", payload.toString(), cleanPat)
            if (resp.code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(formatWriteHttpError(resp.code, resp.body, cleanSlug, isPersian))
                )
            }
            val json = JSONObject(resp.body)
            Result.success(
                GitHubLiveCreatedItem(
                    kind = "ISSUE",
                    number = json.optInt("number", 0),
                    title = json.optString("title", cleanTitle),
                    htmlUrl = json.optString("html_url", "https://github.com/$cleanSlug/issues"),
                    stateLabel = json.optString("state", "open"),
                    repoSlug = cleanSlug,
                    latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                )
            )
        } catch (e: Exception) {
            Log.w(GH_TAG, "createIssue failed for $cleanSlug: ${e.message}")
            Result.failure(
                IllegalStateException(
                    if (isPersian) "ساخت Issue روی GitHub ناموفق بود: ${e.localizedMessage ?: "خطای شبکه"}"
                    else "Failed to create GitHub Issue: ${e.localizedMessage ?: "Network error"}"
                )
            )
        }
    }

    override suspend fun createPullRequest(
        repoSlug: String,
        title: String,
        body: String,
        headBranch: String,
        baseBranch: String,
        isDraft: Boolean,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<GitHubLiveCreatedItem> = withContext(Dispatchers.IO) {
        val startedMs = System.currentTimeMillis()
        val cleanSlug = normalizeSlug(repoSlug)
        val cleanPat = sessionPat?.trim().orEmpty()
        val cleanTitle = title.trim()
        val cleanHead = headBranch.trim()
        val cleanBase = baseBranch.trim()
        if (!isValidRepoSlug(cleanSlug)) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "نام مخزن نامعتبر است (مثال: owner/repo)."
                    else "Invalid repository slug (use owner/repo)."
                )
            )
        }
        if (cleanPat.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException(
                    if (isPersian) "برای ساخت واقعی Pull Request روی GitHub، ابتدا توکن موقت (PAT با دسترسی repo) را وارد کنید."
                    else "A RAM-only GitHub PAT (with repo scope) is required to create a live Pull Request."
                )
            )
        }
        if (cleanTitle.isBlank() || cleanHead.isBlank() || cleanBase.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "عنوان PR و نام شاخه‌های مبدأ (head) و مقصد (base) الزامی هستند."
                    else "PR title, head branch, and base branch are all required."
                )
            )
        }
        if (cleanHead == cleanBase) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "شاخه مبدأ (head) و شاخه مقصد (base) نمی‌توانند یکسان باشند."
                    else "Head branch and base branch must be different."
                )
            )
        }

        val payload = JSONObject().apply {
            put("title", cleanTitle.take(240))
            put("head", cleanHead)
            put("base", cleanBase)
            put("draft", isDraft)
            if (body.isNotBlank()) put("body", body.trim().take(12_000))
        }

        try {
            val resp = httpPostJson("https://api.github.com/repos/$cleanSlug/pulls", payload.toString(), cleanPat)
            if (resp.code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(formatWriteHttpError(resp.code, resp.body, cleanSlug, isPersian))
                )
            }
            val json = JSONObject(resp.body)
            Result.success(
                GitHubLiveCreatedItem(
                    kind = "PR",
                    number = json.optInt("number", 0),
                    title = json.optString("title", cleanTitle),
                    htmlUrl = json.optString("html_url", "https://github.com/$cleanSlug/pulls"),
                    stateLabel = if (json.optBoolean("draft", isDraft)) "draft" else json.optString("state", "open"),
                    repoSlug = cleanSlug,
                    latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                )
            )
        } catch (e: Exception) {
            Log.w(GH_TAG, "createPullRequest failed for $cleanSlug: ${e.message}")
            Result.failure(
                IllegalStateException(
                    if (isPersian) "ساخت Pull Request روی GitHub ناموفق بود: ${e.localizedMessage ?: "خطای شبکه"}"
                    else "Failed to create GitHub Pull Request: ${e.localizedMessage ?: "Network error"}"
                )
            )
        }
    }

    override suspend fun listOpenPullRequestsAndIssues(
        repoSlug: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<List<GitHubLiveInboxItem>> = withContext(Dispatchers.IO) {
        val cleanSlug = normalizeSlug(repoSlug)
        if (!isValidRepoSlug(cleanSlug)) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "نام مخزن نامعتبر است (مثال: owner/repo)."
                    else "Invalid repository slug (use owner/repo)."
                )
            )
        }
        try {
            val resp = httpGet(
                "https://api.github.com/repos/$cleanSlug/issues?state=open&sort=updated&per_page=25",
                sessionPat
            )
            if (resp.code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(formatHttpError(resp.code, cleanSlug, "open", isPersian))
                )
            }
            val arr = JSONArray(resp.body)
            val items = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val number = obj.optInt("number", 0)
                    if (number <= 0) continue
                    val isPr = obj.has("pull_request") && !obj.isNull("pull_request")
                    val labelsArr = obj.optJSONArray("labels")
                    val labels = buildList {
                        if (labelsArr != null) {
                            for (j in 0 until labelsArr.length()) {
                                val lbl = labelsArr.optJSONObject(j)?.optString("name")?.trim().orEmpty()
                                if (lbl.isNotBlank()) add(lbl)
                            }
                        }
                    }
                    add(
                        GitHubLiveInboxItem(
                            number = number,
                            title = obj.optString("title", "#$number").trim(),
                            body = obj.optString("body", "").take(6000),
                            authorLogin = obj.optJSONObject("user")?.optString("login", "unknown").orEmpty().ifBlank { "unknown" },
                            isPullRequest = isPr,
                            state = obj.optString("state", "open"),
                            htmlUrl = obj.optString("html_url", "https://github.com/$cleanSlug/issues/$number"),
                            commentsCount = obj.optInt("comments", 0),
                            updatedAt = obj.optString("updated_at", "").take(16).replace("T", " "),
                            labels = labels
                        )
                    )
                }
            }
            Result.success(items)
        } catch (e: Exception) {
            Log.w(GH_TAG, "listOpenPullRequestsAndIssues failed for $cleanSlug: ${e.message}")
            Result.failure(
                IllegalStateException(
                    if (isPersian) "خواندن فهرست PR و Issueهای باز ناموفق بود: ${e.localizedMessage ?: "خطای شبکه"}"
                    else "Failed to load open PRs & Issues: ${e.localizedMessage ?: "Network error"}"
                )
            )
        }
    }

    override suspend fun fetchPullRequestDiffFiles(
        repoSlug: String,
        prNumber: Int,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<List<GitHubPullRequestDiffFile>> = withContext(Dispatchers.IO) {
        val cleanSlug = normalizeSlug(repoSlug)
        if (!isValidRepoSlug(cleanSlug) || prNumber <= 0) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "مخزن یا شماره Pull Request نامعتبر است."
                    else "Invalid repository slug or Pull Request number."
                )
            )
        }
        try {
            val resp = httpGet(
                "https://api.github.com/repos/$cleanSlug/pulls/$prNumber/files?per_page=20",
                sessionPat
            )
            if (resp.code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(formatHttpError(resp.code, cleanSlug, "PR #$prNumber", isPersian))
                )
            }
            val arr = JSONArray(resp.body)
            val files = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val filename = obj.optString("filename").trim()
                    if (filename.isBlank()) continue
                    add(
                        GitHubPullRequestDiffFile(
                            filename = filename,
                            status = obj.optString("status", "modified"),
                            additions = obj.optInt("additions", 0),
                            deletions = obj.optInt("deletions", 0),
                            patch = obj.optString("patch", "").take(5000)
                        )
                    )
                }
            }
            Result.success(files)
        } catch (e: Exception) {
            Log.w(GH_TAG, "fetchPullRequestDiffFiles failed for $cleanSlug#$prNumber: ${e.message}")
            Result.failure(
                IllegalStateException(
                    if (isPersian) "دریافت فایل‌های تغییریافته PR #$prNumber ناموفق بود: ${e.localizedMessage ?: "خطای شبکه"}"
                    else "Failed to fetch diff files for PR #$prNumber: ${e.localizedMessage ?: "Network error"}"
                )
            )
        }
    }

    override suspend fun postIssueOrPrComment(
        repoSlug: String,
        issueNumber: Int,
        body: String,
        sessionPat: String?,
        isPersian: Boolean
    ): Result<GitHubLiveCreatedItem> = withContext(Dispatchers.IO) {
        val startedMs = System.currentTimeMillis()
        val cleanSlug = normalizeSlug(repoSlug)
        val cleanPat = sessionPat?.trim().orEmpty()
        val cleanBody = body.trim()
        if (!isValidRepoSlug(cleanSlug) || issueNumber <= 0) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "مخزن یا شماره PR/Issue نامعتبر است."
                    else "Invalid repository slug or issue/PR number."
                )
            )
        }
        if (cleanPat.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException(
                    if (isPersian) "برای ثبت کامنت واقعی روی GitHub، ابتدا توکن موقت نشست (PAT) را وارد کنید."
                    else "A RAM-only GitHub PAT is required to post a live comment."
                )
            )
        }
        if (cleanBody.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isPersian) "متن کامنت نمی‌تواند خالی باشد." else "Comment body cannot be empty."
                )
            )
        }
        val payload = JSONObject().apply {
            put("body", cleanBody.take(15_000))
        }
        try {
            val resp = httpPostJson(
                "https://api.github.com/repos/$cleanSlug/issues/$issueNumber/comments",
                payload.toString(),
                cleanPat
            )
            if (resp.code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(formatWriteHttpError(resp.code, resp.body, cleanSlug, isPersian))
                )
            }
            val json = JSONObject(resp.body)
            Result.success(
                GitHubLiveCreatedItem(
                    kind = "COMMENT",
                    number = issueNumber,
                    title = "#$issueNumber Comment",
                    htmlUrl = json.optString("html_url", "https://github.com/$cleanSlug/issues/$issueNumber"),
                    stateLabel = "posted",
                    repoSlug = cleanSlug,
                    latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                )
            )
        } catch (e: Exception) {
            Log.w(GH_TAG, "postIssueOrPrComment failed for $cleanSlug#$issueNumber: ${e.message}")
            Result.failure(
                IllegalStateException(
                    if (isPersian) "ثبت کامنت روی GitHub ناموفق بود: ${e.localizedMessage ?: "خطای شبکه"}"
                    else "Failed to post GitHub comment: ${e.localizedMessage ?: "Network error"}"
                )
            )
        }
    }

    private data class HttpResponse(val code: Int, val body: String)

    private fun httpGet(urlString: String, sessionPat: String? = null): HttpResponse {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github.v3+json")
            setRequestProperty("User-Agent", "DEVEN-Command-OS/14")
            val token = sessionPat?.trim()
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            HttpResponse(code, body)
        } finally {
            conn.disconnect()
        }
    }

    private fun httpPostJson(urlString: String, jsonBody: String, sessionPat: String): HttpResponse {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/vnd.github.v3+json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("User-Agent", "DEVEN-Command-OS/14")
            setRequestProperty("Authorization", "Bearer ${sessionPat.trim()}")
        }
        return try {
            conn.outputStream.use { os ->
                os.write(jsonBody.toByteArray(Charsets.UTF_8))
                os.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            HttpResponse(code, body)
        } finally {
            conn.disconnect()
        }
    }

    private fun extractGitHubApiErrorDetail(rawBody: String): String {
        return runCatching {
            val obj = JSONObject(rawBody)
            val mainMsg = obj.optString("message").trim()
            val errs = obj.optJSONArray("errors")
            val firstErr = errs?.optJSONObject(0)?.optString("message")?.trim().orEmpty()
            when {
                mainMsg.isNotBlank() && firstErr.isNotBlank() -> "$mainMsg ($firstErr)"
                mainMsg.isNotBlank() -> mainMsg
                else -> ""
            }
        }.getOrDefault("")
    }

    private fun formatWriteHttpError(code: Int, rawBody: String, slug: String, isPersian: Boolean): String {
        val apiDetail = extractGitHubApiErrorDetail(rawBody)
        val suffix = if (apiDetail.isNotBlank()) " — $apiDetail" else ""
        return when (code) {
            401 -> if (isPersian) {
                "توکن شخصی GitHub نامعتبر یا منقضی است (HTTP 401)$suffix."
            } else {
                "GitHub PAT is invalid or expired (HTTP 401)$suffix."
            }
            403 -> if (isPersian) {
                "دسترسی نوشتن روی «$slug» مسدود است (HTTP 403). مطمئن شوید توکن دارای مجوز repo / issues / pull_requests است$suffix."
            } else {
                "Write access denied for '$slug' (HTTP 403). Ensure your PAT grants repo / issues / pull_requests scope$suffix."
            }
            404 -> if (isPersian) {
                "مخزن «$slug» یا شاخه مشخص‌شده یافت نشد (HTTP 404)$suffix."
            } else {
                "Repository '$slug' or target branch not found (HTTP 404)$suffix."
            }
            422 -> if (isPersian) {
                "داده‌های ارسالی توسط GitHub رد شد (HTTP 422 — ممکن است شاخه تکراری یا بدون تفاوت باشد)$suffix."
            } else {
                "GitHub rejected the request payload (HTTP 422 — check branch diff or duplicate PR)$suffix."
            }
            else -> if (isPersian) {
                "پاسخ ناموفق از GitHub API برای «$slug» (HTTP $code)$suffix."
            } else {
                "GitHub REST API v3 returned HTTP $code for '$slug'$suffix."
            }
        }
    }

    private fun looksBinary(bytes: ByteArray): Boolean {
        val sampleLen = minOf(bytes.size, 1024)
        var nullBytes = 0
        for (i in 0 until sampleLen) {
            if (bytes[i].toInt() == 0) nullBytes++
        }
        return nullBytes > 2
    }

    private fun isCodeFileName(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".kt") || lower.endsWith(".java") || lower.endsWith(".ts") ||
            lower.endsWith(".tsx") || lower.endsWith(".js") || lower.endsWith(".py") ||
            lower.endsWith(".go") || lower.endsWith(".rs") || lower.endsWith(".gradle.kts") ||
            lower.endsWith(".xml") || lower.endsWith(".json") || lower.endsWith(".swift")
    }

    private fun formatHttpError(code: Int, slug: String, branch: String, isPersian: Boolean): String =
        when (code) {
            401 -> if (isPersian) {
                "توکن شخصی GitHub نامعتبر یا منقضی است (HTTP 401)."
            } else {
                "GitHub Personal Access Token is invalid or expired (HTTP 401)."
            }
            404 -> if (isPersian) {
                "مخزن «$slug» یا شاخه/مسیر درخواستی یافت نشد (HTTP 404)."
            } else {
                "GitHub repository '$slug' or requested branch/path not found (HTTP 404)."
            }
            403 -> if (isPersian) {
                "محدودیت نرخ (Rate Limit) یا عدم دسترسی عمومی GitHub API رخ داد (HTTP 403). می‌توانید توکن موقت نشست اضافه کنید."
            } else {
                "GitHub API rate limit reached or private repo access denied (HTTP 403). Add a temporary session PAT to increase limits."
            }
            else -> if (isPersian) {
                "پاسخ ناموفق از GitHub REST API v3 برای «$slug» (HTTP $code)."
            } else {
                "GitHub REST API v3 returned HTTP $code for '$slug'."
            }
        }

    companion object {
        fun normalizeSlug(raw: String): String =
            raw.trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .removePrefix("github.com/")
                .removeSuffix(".git")
                .trim('/')

        fun isValidRepoSlug(slug: String): Boolean {
            val parts = slug.split("/")
            return parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank() &&
                !slug.contains(" ")
        }
    }
}
