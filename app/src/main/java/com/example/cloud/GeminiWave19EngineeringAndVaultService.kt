package com.example.cloud

import com.example.models.GitHubPullRequestDiffFile
import com.example.models.PrGeneratedTestsResult
import com.example.models.PrSecurityAuditReport
import com.example.models.PrSecurityFinding
import com.example.models.SecurityFindingSeverity
import com.example.models.VaultNoteAiEnrichment
import com.example.models.VaultSmartLinkValidator
import com.google.firebase.ai.type.Schema
import org.json.JSONObject

/**
 * Testable gateway for Wave 19 Gemini 4 engineering & Vault AI workflows.
 */
interface GeminiWave19Gateway {
    suspend fun generatePrUnitTests(
        repoSlug: String,
        prNumber: Int,
        file: GitHubPullRequestDiffFile,
        isPersian: Boolean
    ): Result<PrGeneratedTestsResult>

    suspend fun auditPrSecurity(
        repoSlug: String,
        prNumber: Int,
        file: GitHubPullRequestDiffFile,
        isPersian: Boolean
    ): Result<PrSecurityAuditReport>

    suspend fun summarizeAndLinkVaultNote(
        noteId: String,
        noteTitle: String,
        noteBody: String,
        existingNoteTitles: List<String>,
        isPersian: Boolean
    ): Result<VaultNoteAiEnrichment>
}

/**
 * Production Wave 19 AI service backed exclusively by [Gemini4FailoverExecutor]
 * (`gemini-4-hydrogen` LOW -> `gemini-3.5-flash-lite` MINIMAL) with strict JSON schemas
 * and zero mock fallbacks.
 */
class GeminiWave19EngineeringAndVaultService : GeminiWave19Gateway {

    private val securityAuditSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(
                    description = "Concise 1-2 sentence security assessment of the diff."
                ),
                "findings" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(description = "Short vulnerability or risk title."),
                            "severity" to Schema.string(description = "Strictly one of HIGH, MEDIUM, or LOW."),
                            "reason" to Schema.string(description = "Why this diff introduces or risks this issue."),
                            "fix" to Schema.string(description = "Concrete remediation or secure code change.")
                        )
                    ),
                    description = "List of real security or reliability findings from the diff (empty if clean)."
                )
            )
        )
    }

    private val vaultEnrichmentSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(
                    description = "Crisp 2-sentence TL;DR summary of the Vault note."
                ),
                "keyTakeaways" to Schema.array(
                    items = Schema.string(),
                    description = "2 to 4 concrete key takeaways from the note."
                ),
                "suggestedTags" to Schema.array(
                    items = Schema.string(),
                    description = "3 to 5 concise lowercase hashtags without spaces."
                ),
                "suggestedWikiLinks" to Schema.array(
                    items = Schema.string(),
                    description = "Exact titles selected strictly from the provided existing Vault note list."
                )
            )
        )
    }

    override suspend fun generatePrUnitTests(
        repoSlug: String,
        prNumber: Int,
        file: GitHubPullRequestDiffFile,
        isPersian: Boolean
    ): Result<PrGeneratedTestsResult> {
        val clippedPatch = file.patch.take(6000).ifBlank { "(No textual patch available)" }
        val commentLang = if (isPersian) {
            "Add brief Persian comments for test case intent, keeping code identifiers and assertions in clean Kotlin/JUnit."
        } else {
            "Use clean, idiomatic English names and brief comments."
        }
        val prompt = """
            You are a Senior QA & Android/Backend Test Engineer.
            Write focused unit tests covering the happy path, edge cases, and failure handling for the diff below.
            $commentLang
            Return runnable test code (prefer Kotlin JUnit4 when Kotlin/Java, or match the file's language).
            Repository: $repoSlug
            PR: #$prNumber
            File: ${file.filename} (+${file.additions}/-${file.deletions})

            ```diff
            $clippedPatch
            ```
        """.trimIndent()

        return Gemini4FailoverExecutor.generateTextWithFailover(
            prompt = prompt,
            maxOutputTokens = 3072
        ).map { res ->
            PrGeneratedTestsResult(
                filename = file.filename,
                testCode = res.text,
                modelUsed = res.modelUsed,
                latencyMs = res.latencyMs
            )
        }
    }

    override suspend fun auditPrSecurity(
        repoSlug: String,
        prNumber: Int,
        file: GitHubPullRequestDiffFile,
        isPersian: Boolean
    ): Result<PrSecurityAuditReport> {
        val langRule = if (isPersian) {
            "Write summary, title, reason, and fix in clear professional Persian. Keep severity strictly HIGH, MEDIUM, or LOW."
        } else {
            "Write summary, title, reason, and fix in crisp security-engineer English. Keep severity strictly HIGH, MEDIUM, or LOW."
        }
        val clippedPatch = file.patch.take(6000).ifBlank { "(No textual patch available)" }
        val prompt = """
            You are an Application Security Reviewer auditing a real Pull Request diff.
            Check for: hardcoded secrets/tokens, injection, insecure deserialization, missing auth/permission checks, path traversal, race conditions, unsafe exception handling, and memory/resource leaks.
            Be strictly honest to the diff — do not invent vulnerabilities unrelated to the patch.
            $langRule
            Repository: $repoSlug
            PR: #$prNumber
            File: ${file.filename}

            ```diff
            $clippedPatch
            ```
        """.trimIndent()

        return Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
            schema = securityAuditSchema,
            prompt = prompt,
            maxOutputTokens = 3072
        ).mapCatching { res ->
            parseSecurityReportJson(file.filename, res.text, res.modelUsed, res.latencyMs, isPersian)
        }
    }

    override suspend fun summarizeAndLinkVaultNote(
        noteId: String,
        noteTitle: String,
        noteBody: String,
        existingNoteTitles: List<String>,
        isPersian: Boolean
    ): Result<VaultNoteAiEnrichment> {
        val candidates = existingNoteTitles
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(noteTitle.trim(), ignoreCase = true) }
            .distinct()
            .take(40)
        val candidatesBlock = if (candidates.isEmpty()) "(none)" else candidates.joinToString("\n") { "- $it" }
        val langRule = if (isPersian) {
            "Write summary and keyTakeaways in crisp, clear Persian. Keep suggestedWikiLinks EXACTLY matching the existing titles list."
        } else {
            "Write summary and keyTakeaways in crisp English. Keep suggestedWikiLinks EXACTLY matching the existing titles list."
        }
        val prompt = """
            You are a Knowledge Graph Architect organizing a personal Obsidian-style Vault.
            $langRule

            Current Note Title: $noteTitle
            Current Note Body:
            ${noteBody.take(5500)}

            Existing Vault Note Titles (ONLY pick suggestedWikiLinks from this exact list):
            $candidatesBlock

            Return strictly valid JSON matching the schema.
        """.trimIndent()

        return Gemini4FailoverExecutor.generateStructuredJsonWithFailover(
            schema = vaultEnrichmentSchema,
            prompt = prompt,
            maxOutputTokens = 2048
        ).mapCatching { res ->
            parseVaultEnrichmentJson(
                noteId = noteId,
                noteTitle = noteTitle,
                rawJson = res.text,
                existingNoteTitles = candidates,
                modelUsed = res.modelUsed,
                latencyMs = res.latencyMs,
                isPersian = isPersian
            )
        }
    }

    companion object {
        fun parseSecurityReportJson(
            filename: String,
            rawJson: String,
            modelUsed: String,
            latencyMs: Long,
            isPersian: Boolean
        ): PrSecurityAuditReport {
            val json = JSONObject(rawJson)
            val summary = json.optString("summary").trim()
            val findings = buildList {
                val arr = json.optJSONArray("findings")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val title = obj.optString("title").trim()
                        if (title.isBlank()) continue
                        val sevRaw = obj.optString("severity", "LOW").trim().uppercase()
                        val severity = SecurityFindingSeverity.entries.firstOrNull { it.name == sevRaw }
                            ?: SecurityFindingSeverity.LOW
                        add(
                            PrSecurityFinding(
                                title = title,
                                severity = severity,
                                reason = obj.optString("reason").trim(),
                                fix = obj.optString("fix").trim()
                            )
                        )
                    }
                }
            }
            if (summary.isBlank() && findings.isEmpty()) {
                throw IllegalStateException(
                    if (isPersian) "گزارش امنیتی خالی برگشت." else "Security audit returned empty output."
                )
            }
            return PrSecurityAuditReport(
                filename = filename,
                summary = summary,
                findings = findings,
                modelUsed = modelUsed,
                latencyMs = latencyMs
            )
        }

        fun parseVaultEnrichmentJson(
            noteId: String,
            noteTitle: String,
            rawJson: String,
            existingNoteTitles: List<String>,
            modelUsed: String,
            latencyMs: Long,
            isPersian: Boolean
        ): VaultNoteAiEnrichment {
            val json = JSONObject(rawJson)
            val summary = json.optString("summary").trim()
            val takeaways = buildList {
                val arr = json.optJSONArray("keyTakeaways")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i).trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            val rawTags = buildList {
                val arr = json.optJSONArray("suggestedTags")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i).trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            val rawLinks = buildList {
                val arr = json.optJSONArray("suggestedWikiLinks")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i).trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            if (summary.isBlank() && takeaways.isEmpty()) {
                throw IllegalStateException(
                    if (isPersian) "خلاصه یادداشت خالی بود." else "Vault note summary returned empty output."
                )
            }
            return VaultNoteAiEnrichment(
                noteId = noteId,
                summary = summary,
                keyTakeaways = takeaways.take(5),
                suggestedTags = VaultSmartLinkValidator.normalizeTags(rawTags),
                suggestedWikiLinks = VaultSmartLinkValidator.filterRealNoteWikiLinks(
                    rawLinks = rawLinks,
                    currentNoteTitle = noteTitle,
                    existingTitles = existingNoteTitles
                ),
                modelUsed = modelUsed,
                latencyMs = latencyMs
            )
        }
    }
}
