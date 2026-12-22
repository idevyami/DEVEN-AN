package com.example.cloud

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val AUTH_TAG = "DevenGoogleAuth"
private const val FIRESTORE_ERROR_TAG = "FirestoreError"

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e(FIRESTORE_ERROR_TAG, "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class CloudWorkspaceSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val harmonyScorePercent: Long = 100L,
    val alignedSubsystemsCount: Long = 10L,
    val sha256DigestHex: String = "",
    val powerProfileName: String = "BALANCED_SMART",
    val summaryFa: String = "",
    val summaryEn: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudObsidianNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val folder: String = "01_Unified_OmniSync",
    val markdownBody: String = "",
    val wikiLinks: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSteroidsSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val masterGoalTitleFa: String = "",
    val masterGoalTitleEn: String = "",
    val compactCapsuleDigest: String = "",
    val activeAppChain: String = "",
    val completedStepsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudRecordedSkill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slug: String = "",
    val titleFa: String = "",
    val titleEn: String = "",
    val descriptionFa: String = "",
    val descriptionEn: String = "",
    val category: String = "HYBRID_OMNI",
    val voiceTriggerPhrase: String = "",
    val skillMarkdown: String = "",
    val stepsCount: Long = 0L,
    val runsCount: Long = 0L,
    val pinnedToWidget: Boolean = false,
    val scheduledEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSharedSkill(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val slug: String = "",
    val titleFa: String = "",
    val titleEn: String = "",
    val descriptionFa: String = "",
    val descriptionEn: String = "",
    val category: String = "HYBRID_OMNI",
    val voiceTriggerPhrase: String = "",
    val skillMarkdown: String = "",
    val stepsCount: Long = 1L,
    val installsCount: Long = 0L,
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudChatThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val summaryPreview: String = "",
    val recentMessages: List<String> = emptyList(),
    val messageCount: Long = 0L,
    val pinnedCount: Long = 0L,
    val activeThread: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudWorkspaceProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val status: String = "ACTIVE",
    val taskSummaries: List<String> = emptyList(),
    val completedTasksCount: Long = 0L,
    val totalTasksCount: Long = 0L,
    val progressPercent: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CloudSyncStateSnapshot(
    val signedInEmail: String? = null,
    val signedInDisplayName: String? = null,
    val signedInUid: String? = null,
    val isSyncing: Boolean = false,
    val syncedNotesCount: Int = 0,
    val syncedSnapshotsCount: Int = 0,
    val syncedSessionsCount: Int = 0,
    val syncedSkillsCount: Int = 0,
    val syncedChatThreadsCount: Int = 0,
    val syncedProjectsCount: Int = 0,
    val sharedSkillsCount: Int = 0,
    val lastSyncedSha256Short: String = "—",
    val statusMessageFa: String = "برای همگام‌سازی ابری چنددستگاهی با حساب گوگل وارد شوید.",
    val statusMessageEn: String = "Sign in with Google to enable cross-device Firestore cloud sync.",
    val errorMessage: String? = null
)

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

/**
 * Jetpack Credential Manager Google Sign-In helper.
 * Each GetCredentialRequest carries strictly one option (GetSignInWithGoogleOption for interactive,
 * GetGoogleIdOption for silent auto sign-in). Zero anonymous or password auth fallbacks.
 */
object DevenGoogleAuthHelper {

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.w("DevenCloudAuth", "default_web_client_id missing for silent sign-in", e)
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (_: NoCredentialException) {
                onUnauthenticated()
            } catch (e: Exception) {
                Log.w("DevenCloudAuth", "Silent credential check failed", e)
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.w("DevenCloudAuth", "default_web_client_id missing for interactive sign-in", e)
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
            return
        }
        val activity = context as? Activity
        if (activity == null) {
            onAuthError("Activity context required for Google Sign-In")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: NoCredentialException) {
                Log.w(AUTH_TAG, "No Google credential available on device: ${e.message}", e)
                onAuthError("No Google account found on this device. Add a Google account in Settings to enable Cloud Sync.")
            } catch (e: Exception) {
                Log.e(AUTH_TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Sign in failed")
            }
        }
    }

    fun signOutSafely(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onBeforeSignOut: () -> Unit = {},
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    onBeforeSignOut()
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }
}

/**
 * Firestore repository bound exclusively to the provisioned named database
 * (R.string.firestore_database_id). All reads and writes require an authenticated Google UID
 * and target user-scoped collections under /users/{uid}/... matching firestore.rules 1:1.
 */
class DevenCloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun sanitizeDocId(raw: String, fallbackPrefix: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        return cleaned.ifBlank { "${fallbackPrefix}_${System.currentTimeMillis()}" }
    }

    fun observeObsidianNotes(userId: String): Flow<List<CloudObsidianNote>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user listener." }
        val path = "users/$uid/obsidian_notes"
        emitAll(
            db.collection("users").document(uid).collection("obsidian_notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudObsidianNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWorkspaceSnapshots(userId: String): Flow<List<CloudWorkspaceSnapshot>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user listener." }
        val path = "users/$uid/workspace_snapshots"
        emitAll(
            db.collection("users").document(uid).collection("workspace_snapshots")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudWorkspaceSnapshot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSteroidsSessions(userId: String): Flow<List<CloudSteroidsSession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user listener." }
        val path = "users/$uid/steroids_sessions"
        emitAll(
            db.collection("users").document(uid).collection("steroids_sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSteroidsSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushWorkspaceSnapshot(
        snapshotId: String,
        harmonyScorePercent: Int,
        alignedSubsystemsCount: Int,
        sha256DigestHex: String,
        powerProfileName: String,
        summaryFa: String,
        summaryEn: String
    ): Result<Unit> {
        val docId = sanitizeDocId(snapshotId, "snap")
        var docPath = "users/unauthenticated/workspace_snapshots/$docId"
        return try {
            val uid = requireUserId()
            val safeProfile = if (powerProfileName in setOf(
                    "TURBO_LOW_LATENCY",
                    "BALANCED_SMART",
                    "BATTERY_ECO_SAVER"
                )
            ) powerProfileName else "BALANCED_SMART"
            val docRef = db.collection("users").document(uid)
                .collection("workspace_snapshots").document(docId)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "harmonyScorePercent" to harmonyScorePercent.coerceIn(0, 100),
                        "alignedSubsystemsCount" to alignedSubsystemsCount.coerceIn(0, 10),
                        "sha256DigestHex" to sha256DigestHex.take(128).ifBlank { "00000000" },
                        "powerProfileName" to safeProfile,
                        "summaryFa" to summaryFa.take(1000),
                        "summaryEn" to summaryEn.take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "harmonyScorePercent" to harmonyScorePercent.coerceIn(0, 100),
                        "alignedSubsystemsCount" to alignedSubsystemsCount.coerceIn(0, 10),
                        "sha256DigestHex" to sha256DigestHex.take(128).ifBlank { "00000000" },
                        "powerProfileName" to safeProfile,
                        "summaryFa" to summaryFa.take(1000),
                        "summaryEn" to summaryEn.take(1000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushObsidianNote(
        noteId: String,
        title: String,
        folder: String,
        markdownBody: String,
        wikiLinks: List<String>,
        tags: List<String>
    ): Result<Unit> {
        val docId = sanitizeDocId(noteId, "note")
        var docPath = "users/unauthenticated/obsidian_notes/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("obsidian_notes").document(docId)
            docPath = docRef.path
            val safeTitle = title.trim().ifBlank { "Untitled Note" }.take(240)
            val safeFolder = folder.trim().ifBlank { "01_Unified_OmniSync" }.take(160)
            val safeBody = markdownBody.take(40000)
            val safeLinks = wikiLinks.map { it.take(120) }.take(40)
            val safeTags = tags.map { it.take(80) }.take(25)

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "folder" to safeFolder,
                        "markdownBody" to safeBody,
                        "wikiLinks" to safeLinks,
                        "tags" to safeTags,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "folder" to safeFolder,
                        "markdownBody" to safeBody,
                        "wikiLinks" to safeLinks,
                        "tags" to safeTags,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushSteroidsSession(
        sessionId: String,
        masterGoalTitleFa: String,
        masterGoalTitleEn: String,
        compactCapsuleDigest: String,
        activeAppChain: String,
        completedStepsCount: Int
    ): Result<Unit> {
        val docId = sanitizeDocId(sessionId, "steroids")
        var docPath = "users/unauthenticated/steroids_sessions/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("steroids_sessions").document(docId)
            docPath = docRef.path
            val safeFa = masterGoalTitleFa.trim().ifBlank { "هدف کلان استروئید" }.take(500)
            val safeEn = masterGoalTitleEn.trim().ifBlank { "Steroids Master Goal" }.take(500)
            val safeDigest = compactCapsuleDigest.take(16000)
            val safeChain = activeAppChain.take(500)
            val safeSteps = completedStepsCount.coerceIn(0, 10000)

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "masterGoalTitleFa" to safeFa,
                        "masterGoalTitleEn" to safeEn,
                        "compactCapsuleDigest" to safeDigest,
                        "activeAppChain" to safeChain,
                        "completedStepsCount" to safeSteps,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "masterGoalTitleFa" to safeFa,
                        "masterGoalTitleEn" to safeEn,
                        "compactCapsuleDigest" to safeDigest,
                        "activeAppChain" to safeChain,
                        "completedStepsCount" to safeSteps,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeRecordedSkills(userId: String): Flow<List<CloudRecordedSkill>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user listener." }
        val path = "users/$uid/recorded_skills"
        emitAll(
            db.collection("users").document(uid).collection("recorded_skills")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudRecordedSkill::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushRecordedSkill(
        skillId: String,
        slug: String,
        titleFa: String,
        titleEn: String,
        descriptionFa: String,
        descriptionEn: String,
        category: String,
        voiceTriggerPhrase: String,
        skillMarkdown: String,
        stepsCount: Int,
        runsCount: Int,
        pinnedToWidget: Boolean,
        scheduledEnabled: Boolean
    ): Result<Unit> {
        val docId = sanitizeDocId(skillId, "skill")
        var docPath = "users/unauthenticated/recorded_skills/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("recorded_skills").document(docId)
            docPath = docRef.path
            val safeCategory = if (category in setOf(
                    "APP_CONNECT",
                    "PHONE_CONTROL",
                    "AI_WORKFLOW",
                    "HYBRID_OMNI"
                )
            ) category else "HYBRID_OMNI"
            val safeSlug = slug.trim().ifBlank { docId }.take(120)
            val safeFa = titleFa.trim().ifBlank { "مهارت ضبط‌شده" }.take(240)
            val safeEn = titleEn.trim().ifBlank { "Recorded Skill" }.take(240)
            val safeDescFa = descriptionFa.take(1000)
            val safeDescEn = descriptionEn.take(1000)
            val safeVoice = voiceTriggerPhrase.take(160)
            val safeMd = skillMarkdown.ifBlank { "# $safeEn" }.take(40000)
            val safeSteps = stepsCount.coerceIn(0, 100)
            val safeRuns = runsCount.coerceIn(0, 100000)

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "slug" to safeSlug,
                        "titleFa" to safeFa,
                        "titleEn" to safeEn,
                        "descriptionFa" to safeDescFa,
                        "descriptionEn" to safeDescEn,
                        "category" to safeCategory,
                        "voiceTriggerPhrase" to safeVoice,
                        "skillMarkdown" to safeMd,
                        "stepsCount" to safeSteps,
                        "runsCount" to safeRuns,
                        "pinnedToWidget" to pinnedToWidget,
                        "scheduledEnabled" to scheduledEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "slug" to safeSlug,
                        "titleFa" to safeFa,
                        "titleEn" to safeEn,
                        "descriptionFa" to safeDescFa,
                        "descriptionEn" to safeDescEn,
                        "category" to safeCategory,
                        "voiceTriggerPhrase" to safeVoice,
                        "skillMarkdown" to safeMd,
                        "stepsCount" to safeSteps,
                        "runsCount" to safeRuns,
                        "pinnedToWidget" to pinnedToWidget,
                        "scheduledEnabled" to scheduledEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRecordedSkill(skillId: String): Result<Unit> {
        val docId = sanitizeDocId(skillId, "skill")
        var docPath = "users/unauthenticated/recorded_skills/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("recorded_skills").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeSharedSkills(): Flow<List<CloudSharedSkill>> = flow {
        val uid = requireUserId()
        val path = "shared_skills"
        emitAll(
            db.collection("shared_skills")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSharedSkill::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.installsCount }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun publishSharedSkill(
        skillId: String,
        authorName: String,
        slug: String,
        titleFa: String,
        titleEn: String,
        descriptionFa: String,
        descriptionEn: String,
        category: String,
        voiceTriggerPhrase: String,
        skillMarkdown: String,
        stepsCount: Int,
        tags: List<String>
    ): Result<String> {
        val docId = sanitizeDocId("shared_${slug}_${skillId.takeLast(6)}", "shared_skill")
        var docPath = "shared_skills/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("shared_skills").document(docId)
            docPath = docRef.path
            val safeCategory = if (category in setOf(
                    "APP_CONNECT",
                    "PHONE_CONTROL",
                    "AI_WORKFLOW",
                    "HYBRID_OMNI"
                )
            ) category else "HYBRID_OMNI"
            val safeAuthorName = authorName.trim().ifBlank { "DEVEN Creator" }.take(120)
            val safeSlug = slug.trim().ifBlank { docId }.take(120)
            val safeFa = titleFa.trim().ifBlank { "مهارت اشتراکی" }.take(240)
            val safeEn = titleEn.trim().ifBlank { "Shared Skill" }.take(240)
            val safeDescFa = descriptionFa.take(1000)
            val safeDescEn = descriptionEn.take(1000)
            val safeVoice = voiceTriggerPhrase.take(160)
            val safeMd = skillMarkdown.ifBlank { "# $safeEn" }.take(40000)
            val safeSteps = stepsCount.coerceIn(1, 100)
            val safeTags = tags.map { it.take(40) }.filter { it.isNotBlank() }.take(15)

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "authorName" to safeAuthorName,
                        "slug" to safeSlug,
                        "titleFa" to safeFa,
                        "titleEn" to safeEn,
                        "descriptionFa" to safeDescFa,
                        "descriptionEn" to safeDescEn,
                        "category" to safeCategory,
                        "voiceTriggerPhrase" to safeVoice,
                        "skillMarkdown" to safeMd,
                        "stepsCount" to safeSteps,
                        "tags" to safeTags,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "authorUid" to uid,
                        "authorName" to safeAuthorName,
                        "slug" to safeSlug,
                        "titleFa" to safeFa,
                        "titleEn" to safeEn,
                        "descriptionFa" to safeDescFa,
                        "descriptionEn" to safeDescEn,
                        "category" to safeCategory,
                        "voiceTriggerPhrase" to safeVoice,
                        "skillMarkdown" to safeMd,
                        "stepsCount" to safeSteps,
                        "installsCount" to 0L,
                        "tags" to safeTags,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementSharedSkillInstallCount(skillId: String): Result<Unit> {
        val docId = sanitizeDocId(skillId, "shared_skill")
        val docPath = "shared_skills/$docId"
        return try {
            requireUserId()
            val docRef = db.collection("shared_skills").document(docId)
            docRef.update(
                mapOf(
                    "installsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedSkill(skillId: String): Result<Unit> {
        val docId = sanitizeDocId(skillId, "shared_skill")
        val docPath = "shared_skills/$docId"
        return try {
            requireUserId()
            db.collection("shared_skills").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeChatThreads(userId: String): Flow<List<CloudChatThread>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user listener." }
        val path = "users/$uid/chat_threads"
        emitAll(
            db.collection("users").document(uid).collection("chat_threads")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudChatThread::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushChatThread(
        threadId: String,
        title: String,
        summaryPreview: String,
        recentMessages: List<String>,
        messageCount: Int,
        pinnedCount: Int,
        activeThread: Boolean
    ): Result<Unit> {
        val docId = sanitizeDocId(threadId, "thread")
        var docPath = "users/unauthenticated/chat_threads/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("chat_threads").document(docId)
            docPath = docRef.path
            val safeTitle = title.trim().ifBlank { "Untitled Thread" }.take(200)
            val safeSummary = summaryPreview.take(1000)
            val safeMessages = recentMessages.map { it.take(500) }.take(40)
            val safeMsgCount = messageCount.coerceIn(0, 5000)
            val safePinned = pinnedCount.coerceIn(0, 500)

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "summaryPreview" to safeSummary,
                        "recentMessages" to safeMessages,
                        "messageCount" to safeMsgCount,
                        "pinnedCount" to safePinned,
                        "activeThread" to activeThread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "summaryPreview" to safeSummary,
                        "recentMessages" to safeMessages,
                        "messageCount" to safeMsgCount,
                        "pinnedCount" to safePinned,
                        "activeThread" to activeThread,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeProjects(userId: String): Flow<List<CloudWorkspaceProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user listener." }
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudWorkspaceProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushProject(
        projectId: String,
        name: String,
        description: String,
        status: String,
        taskSummaries: List<String>,
        completedTasksCount: Int,
        totalTasksCount: Int,
        progressPercent: Int
    ): Result<Unit> {
        val docId = sanitizeDocId(projectId, "proj")
        var docPath = "users/unauthenticated/projects/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("projects").document(docId)
            docPath = docRef.path
            val safeName = name.trim().ifBlank { "DEVEN Project" }.take(200)
            val safeDesc = description.take(2000)
            val safeStatus = if (status in setOf("ACTIVE", "PLANNING", "COMPLETED", "ARCHIVED")) status else "ACTIVE"
            val safeTasks = taskSummaries.map { it.take(240) }.take(60)
            val safeDone = completedTasksCount.coerceIn(0, 5000)
            val safeTotal = totalTasksCount.coerceIn(0, 5000)
            val safePct = progressPercent.coerceIn(0, 100)

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "description" to safeDesc,
                        "status" to safeStatus,
                        "taskSummaries" to safeTasks,
                        "completedTasksCount" to safeDone,
                        "totalTasksCount" to safeTotal,
                        "progressPercent" to safePct,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to safeName,
                        "description" to safeDesc,
                        "status" to safeStatus,
                        "taskSummaries" to safeTasks,
                        "completedTasksCount" to safeDone,
                        "totalTasksCount" to safeTotal,
                        "progressPercent" to safePct,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
