package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.cloud.CloudSyncStateSnapshot
import com.example.cloud.DevenGoogleAuthHelper
import com.example.cloud.GeminiInferenceUiState
import com.example.cloud.GeminiReasoningMode
import com.example.cloud.authStateFlow
import com.example.models.MainUiState
import com.example.nativeops.AndroidVoiceCopilotController
import com.example.nativeops.NightlyMaintenanceUiState
import com.example.nativeops.VaultZipOperationReport
import com.example.nativeops.VoiceCopilotUiState
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.sin

@Composable
fun GeminiLiveReasoningCard(
    state: MainUiState,
    geminiState: GeminiInferenceUiState,
    onRunStream: (GeminiReasoningMode, String) -> Unit,
    onRunStructuredPlan: (GeminiReasoningMode, String) -> Unit,
    onSaveOutputToObsidian: (String, String) -> Unit,
    onPromoteOutputToTask: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onSaveOutputToSkill: ((String, String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isFa = state.isPersian
    var selectedMode by remember { mutableStateOf(GeminiReasoningMode.STEROIDS_PLANNER) }
    var promptInput by remember {
        mutableStateOf(
            if (isFa) {
                "هدف فعلی استروئید AI و وضعیت شورای ۹ اپ را تحلیل کن و ۳ گام اجرایی دقیق پیشنهاد بده."
            } else {
                "Analyze the active Steroids AI goal & 9-App Council status and propose 3 concrete next steps."
            }
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("gemini_live_reasoning_card"),
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
        shadowElevation = if (state.isDarkTheme) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VoidemPrimaryAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = if (isFa) "هوش مصنوعی زنده جمینای" else "Gemini Live AI",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isFa) "استدلال زنده Gemini" else "Live Gemini Reasoning",
                            color = VoidemPrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isFa) "تحلیل و پیشنهاد گام اجرایی" else "Streaming analysis & structured plans",
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
                VoidemBadge(
                    text = if (isFa) selectedMode.titleFa else selectedMode.badge,
                    color = VoidemSecondaryAccent
                )
            }

            // Mode selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GeminiReasoningMode.entries.forEach { mode ->
                    val isSelected = mode == selectedMode
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedMode = mode }
                            .testTag("gemini_mode_${mode.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) VoidemPrimaryAccent else VoidemSurfaceElevated
                    ) {
                        Text(
                            text = if (isFa) mode.titleFa else mode.titleEn,
                            color = if (isSelected) VoidemOnAccent else VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gemini_prompt_input"),
                placeholder = {
                    Text(
                        text = if (isFa) "دستور یا پرسش برای استدلال زنده Gemini..." else "Enter directive for live Gemini reasoning...",
                        color = VoidemMutedText,
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VoidemPrimaryAccent,
                    unfocusedBorderColor = VoidemBorderSubtle,
                    focusedTextColor = VoidemPrimaryText,
                    unfocusedTextColor = VoidemPrimaryText,
                    focusedContainerColor = VoidemBackground,
                    unfocusedContainerColor = VoidemBackground
                ),
                shape = RoundedCornerShape(14.dp),
                minLines = 2,
                maxLines = 4
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (promptInput.isNotBlank()) onRunStream(selectedMode, promptInput)
                    },
                    enabled = geminiState !is GeminiInferenceUiState.Loading,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("gemini_stream_run_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isFa) "استریم زنده" else "Live Stream",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (promptInput.isNotBlank()) onRunStructuredPlan(selectedMode, promptInput)
                    },
                    enabled = geminiState !is GeminiInferenceUiState.Loading,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("gemini_structured_json_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VoidemSecondaryAccent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = VoidemSecondaryAccent)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isFa) "برنامه ساختاریافته" else "JSON Action Plan",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }

            // Live State Output Box
            when (geminiState) {
                is GeminiInferenceUiState.Idle -> {
                    Text(
                        text = if (isFa) {
                            "آماده اتصال زنده به Gemini 4 برای برنامه‌ریزی استروئید، سنتز شورا، پرامپت‌فورج و خزانه Obsidian."
                        } else {
                            "Ready for live Gemini 4 inference across Steroids Planner, Council, Forge & Vault."
                        },
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                }

                is GeminiInferenceUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VoidemBackground)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = VoidemPrimaryAccent,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = if (isFa) "در حال برقراری ارتباط ایمن App Check با Gemini 4..." else "Connecting via App Check to Gemini 4...",
                            color = VoidemPrimaryAccent,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                is GeminiInferenceUiState.Streaming -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemBackground,
                        border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "● STREAMING TOKENS...",
                                color = VoidemPrimaryAccent,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                            Text(
                                text = geminiState.partialText,
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                lineHeight = 20.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }

                is GeminiInferenceUiState.Success -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_live_output_box"),
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemBackground,
                        border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VoidemBadge(
                                    text = if (geminiState.usedFallback) {
                                        "FAILOVER • ${geminiState.modelUsed} • ${geminiState.latencyMs}ms"
                                    } else {
                                        "${geminiState.modelUsed} • ${geminiState.latencyMs}ms"
                                    },
                                    color = if (geminiState.usedFallback) VoidemWarning else VoidemSuccess
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (onSaveOutputToSkill != null) {
                                        OutlinedButton(
                                            onClick = {
                                                val title = geminiState.structuredPlan?.suggestedObsidianTitle
                                                    ?: "Gemini ${geminiState.mode.badge}"
                                                onSaveOutputToSkill(title, geminiState.fullText)
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .testTag("gemini_save_skill_button"),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.65f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = if (isFa) "تبدیل خروجی جمینای به مهارت" else "Convert Gemini output to Skill",
                                                tint = VoidemSuccess,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (isFa) "به مهارت" else "To Skill",
                                                color = VoidemSuccess,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = AppFontFamily
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onSpeakText(geminiState.fullText) },
                                        modifier = Modifier.testTag("gemini_speak_output_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = if (isFa) "خواندن صوتی خروجی" else "Read Gemini output aloud",
                                            tint = VoidemSecondaryAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val title = geminiState.structuredPlan?.suggestedObsidianTitle
                                                ?: "Gemini ${geminiState.mode.badge} Insight"
                                            onSaveOutputToObsidian(title, geminiState.fullText)
                                        },
                                        modifier = Modifier.testTag("gemini_save_obsidian_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Save,
                                            contentDescription = if (isFa) "ذخیره در خزانه دانش" else "Save to Obsidian Vault",
                                            tint = VoidemPrimaryAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = geminiState.fullText,
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                lineHeight = 21.sp,
                                fontFamily = AppFontFamily
                            )
                            val plan = geminiState.structuredPlan
                            if (plan != null && plan.recommendedTasks.isNotEmpty()) {
                                HorizontalDivider(color = VoidemBorderSubtle)
                                Text(
                                    text = if (isFa) "تسک‌های استخراج‌شده (${plan.confidencePercent}٪ اطمینان):" else "Extracted Action Tasks (${plan.confidencePercent}% confidence):",
                                    color = VoidemNeonCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                plan.recommendedTasks.take(4).forEach { taskTitle ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(VoidemSurfaceElevated)
                                            .clickable { onPromoteOutputToTask(taskTitle) }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "• $taskTitle",
                                            color = VoidemPrimaryText,
                                            fontSize = 11.sp,
                                            fontFamily = AppFontFamily,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = if (isFa) "+ ثبت تسک" else "+ Add Task",
                                            color = VoidemSuccess,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                is GeminiInferenceUiState.Error -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_error_box"),
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemDanger.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = geminiState.message,
                            color = VoidemDanger,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CloudSyncAndAuthHubCard(
    state: MainUiState,
    cloudState: CloudSyncStateSnapshot,
    onAuthUserChanged: (uid: String?, email: String?, displayName: String?) -> Unit,
    onPushWorkspaceToCloud: () -> Unit,
    onAuthError: (String) -> Unit,
    onStopCloudListeners: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isFa = state.isPersian
    var isSigningIn by remember { mutableStateOf(false) }

    // Reactive Firebase Auth state observation — never queries Firestore while unauthenticated
    LaunchedEffect(Unit) {
        runCatching {
            Firebase.auth.authStateFlow().collectLatest { user ->
                onAuthUserChanged(user?.uid, user?.email, user?.displayName)
            }
        }
    }

    // Attempt silent auto-sign-in once on startup if Google credentials are already authorized
    LaunchedEffect(Unit) {
        runCatching {
            DevenGoogleAuthHelper.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    val u = Firebase.auth.currentUser
                    onAuthUserChanged(u?.uid, u?.email, u?.displayName)
                },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cloud_sync_auth_hub_card"),
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = BorderStroke(
            1.dp,
            if (cloudState.signedInUid != null) VoidemSuccess.copy(alpha = 0.6f) else VoidemBorderSubtle
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                (if (cloudState.signedInUid != null) VoidemSuccess else VoidemInfoColor())
                                    .copy(alpha = 0.18f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (cloudState.signedInUid != null) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                            contentDescription = if (isFa) "همگام‌سازی ابری Firestore" else "Firestore Cloud Sync",
                            tint = if (cloudState.signedInUid != null) VoidemSuccess else VoidemPrimaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isFa) "همگام‌سازی ابری Firestore + حساب گوگل" else "Firestore Cloud Sync + Google Sign-In",
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (cloudState.signedInUid != null) {
                                "${cloudState.signedInEmail ?: cloudState.signedInUid} • ISOLATED /users/{uid}"
                            } else {
                                "ZERO-TRUST AUTH GATE • CREDENTIAL MANAGER"
                            },
                            color = if (cloudState.signedInUid != null) VoidemSuccess else VoidemMutedText,
                            fontSize = 9.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
                VoidemBadge(
                    text = if (cloudState.signedInUid != null) "CONNECTED" else "LOCKED",
                    color = if (cloudState.signedInUid != null) VoidemSuccess else VoidemWarning
                )
            }

            if (cloudState.signedInUid == null) {
                Text(
                    text = if (isFa) cloudState.statusMessageFa else cloudState.statusMessageEn,
                    color = VoidemSecondaryText,
                    fontSize = 11.sp,
                    fontFamily = AppFontFamily
                )
                Button(
                    onClick = {
                        isSigningIn = true
                        DevenGoogleAuthHelper.onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isSigningIn = false
                                val u = Firebase.auth.currentUser
                                onAuthUserChanged(u?.uid, u?.email, u?.displayName)
                            },
                            onAuthError = { msg ->
                                isSigningIn = false
                                onAuthError(msg)
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isSigningIn = false
                            }
                        )
                    },
                    enabled = !isSigningIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.Black,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFa) "ورود با حساب گوگل (Google Sign-In)" else "Sign in with Google",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            } else {
                // Auth-gated composition keyed by uid so account switches reset cleanly
                key(cloudState.signedInUid) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MiniCloudStatChip(
                            label = if (isFa) "یادداشت ابری" else "Cloud Notes",
                            value = "${cloudState.syncedNotesCount}",
                            color = VoidemPrimaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        MiniCloudStatChip(
                            label = if (isFa) "اسنپ‌شات" else "Snapshots",
                            value = "${cloudState.syncedSnapshotsCount}",
                            color = VoidemSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        MiniCloudStatChip(
                            label = if (isFa) "استروئید" else "Steroids",
                            value = "${cloudState.syncedSessionsCount}",
                            color = VoidemSecondaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MiniCloudStatChip(
                            label = if (isFa) "رشته گفتگو" else "Threads",
                            value = "${cloudState.syncedChatThreadsCount}",
                            color = VoidemNeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                        MiniCloudStatChip(
                            label = if (isFa) "پروژه‌ها" else "Projects",
                            value = "${cloudState.syncedProjectsCount}",
                            color = VoidemWarning,
                            modifier = Modifier.weight(1f)
                        )
                        MiniCloudStatChip(
                            label = if (isFa) "مهارت‌ها" else "Skills",
                            value = "${cloudState.syncedSkillsCount}",
                            color = VoidemSuccess,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = if (isFa) cloudState.statusMessageFa else cloudState.statusMessageEn,
                        color = VoidemSecondaryText,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPushWorkspaceToCloud,
                            enabled = !cloudState.isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cloud_push_sync_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSuccess,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            if (cloudState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.Black,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isFa) "ارسال و همگام‌سازی ابری" else "Sync Workspace to Cloud",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                DevenGoogleAuthHelper.signOutSafely(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onBeforeSignOut = onStopCloudListeners,
                                    onSignOutComplete = {
                                        onAuthUserChanged(null, null, null)
                                    }
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("google_sign_out_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = VoidemDanger)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = if (isFa) "خروج از حساب" else "Sign out", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (!cloudState.errorMessage.isNullOrBlank()) {
                Text(
                    text = cloudState.errorMessage,
                    color = VoidemDanger,
                    fontSize = 11.sp,
                    fontFamily = AppFontFamily
                )
            }
        }
    }
}

@Composable
private fun VoidemInfoColor(): Color = VoidemNeonCyan

@Composable
private fun MiniCloudStatChip(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = VoidemBackground,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = color,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = MonoFontFamily
            )
            Text(
                text = label,
                color = VoidemSecondaryText,
                fontSize = 9.sp,
                fontFamily = AppFontFamily,
                maxLines = 1
            )
        }
    }
}

@Composable
fun VoiceCopilotSheetDialog(
    isPersian: Boolean,
    voiceState: VoiceCopilotUiState,
    onDismiss: () -> Unit,
    onVoiceStateUpdate: (VoiceCopilotUiState) -> Unit,
    onTranscriptReady: (String) -> String
) {
    val context = LocalContext.current
    var activeLocale by remember { mutableStateOf(if (isPersian) "fa-IR" else "en-US") }

    val controller = remember(context) {
        AndroidVoiceCopilotController(
            context = context,
            onListeningChanged = { listening ->
                onVoiceStateUpdate(voiceState.copy(isListening = listening, errorMessage = null))
            },
            onPartialResult = { partial ->
                onVoiceStateUpdate(voiceState.copy(partialTranscript = partial))
            },
            onFinalResult = { finalText ->
                val reply = onTranscriptReady(finalText)
                onVoiceStateUpdate(
                    voiceState.copy(
                        isListening = false,
                        partialTranscript = "",
                        lastFinalTranscript = finalText,
                        lastSpokenReply = reply
                    )
                )
            },
            onSpeakingChanged = { speaking ->
                onVoiceStateUpdate(voiceState.copy(isSpeaking = speaking))
            },
            onError = { err ->
                onVoiceStateUpdate(voiceState.copy(isListening = false, errorMessage = err))
            }
        )
    }

    LaunchedEffect(voiceState.lastSpokenReply) {
        if (voiceState.lastSpokenReply.isNotBlank()) {
            controller.speak(voiceState.lastSpokenReply, activeLocale)
        }
    }

    DisposableEffect(controller) {
        onDispose { controller.release() }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onVoiceStateUpdate(voiceState.copy(permissionMissing = false, errorMessage = null))
            controller.startListening(activeLocale)
        } else {
            onVoiceStateUpdate(
                voiceState.copy(
                    permissionMissing = true,
                    errorMessage = if (isPersian) {
                        "برای فرماندهی صوتی، دسترسی میکروفون لازم است."
                    } else {
                        "Microphone permission is required for Voice Copilot."
                    }
                )
            )
        }
    }

    val waveTransition = rememberInfiniteTransition(label = "voice_wave")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Dialog(
        onDismissRequest = {
            controller.stopListening()
            controller.stopSpeaking()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .testTag("voice_copilot_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = VoidemSurface,
            border = if (com.example.ui.theme.L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle),
            shadowElevation = if (com.example.ui.theme.L.isDarkTheme) 0.dp else 10.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = if (isPersian) "دستیار صوتی" else "Voice Copilot",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isPersian) "دستیار صوتی دوطرفه DEVEN" else "DEVEN Two-Way Voice Copilot",
                                color = VoidemPrimaryText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = if (isPersian) {
                                    "تشخیص گفتار و خوانش صوتی • ${if (activeLocale == "fa-IR") "فارسی" else "انگلیسی"}"
                                } else {
                                    "SPEECH RECOGNIZER + TTS • $activeLocale"
                                },
                                color = VoidemSecondaryAccent,
                                fontSize = 10.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            controller.stopListening()
                            controller.stopSpeaking()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_voice_copilot_button")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = if (isPersian) "بستن دستیار صوتی" else "Close Voice Copilot",
                            tint = VoidemSecondaryText
                        )
                    }
                }

                // Live Cyan/Violet Waveform Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VoidemBackground)
                ) {
                    val bars = 28
                    val step = size.width / (bars + 1)
                    val centerY = size.height / 2f
                    for (i in 1..bars) {
                        val amp = if (voiceState.isListening || voiceState.isSpeaking) {
                            (0.28f + 0.65f * kotlin.math.abs(sin(wavePhase + i * 0.42f))).toFloat()
                        } else {
                            0.14f
                        }
                        val barHalf = (size.height * 0.42f) * amp
                        val barColor = if (i % 2 == 0) VoidemPrimaryAccent else VoidemSecondaryAccent
                        drawLine(
                            color = barColor,
                            start = Offset(step * i, centerY - barHalf),
                            end = Offset(step * i, centerY + barHalf),
                            strokeWidth = 6f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Locale toggle + Mic trigger + Stop TTS
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                activeLocale = if (activeLocale == "fa-IR") "en-US" else "fa-IR"
                            }
                            .testTag("voice_locale_toggle_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = VoidemSurfaceElevated,
                        border = if (com.example.ui.theme.L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (activeLocale == "fa-IR") {
                                    if (isPersian) "فارسی" else "FA"
                                } else {
                                    "EN"
                                },
                                color = VoidemPrimaryAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (voiceState.isListening) {
                                controller.stopListening()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    controller.startListening(activeLocale)
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("voice_mic_trigger_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (voiceState.isListening) VoidemDanger else VoidemPrimaryAccent,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Icon(
                            imageVector = if (voiceState.isListening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (isPersian) "میکروفون" else "Voice Mic",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (voiceState.isListening) {
                                if (isPersian) "توقف شنود" else "Stop Listening"
                            } else {
                                if (isPersian) "شروع فرمان صوتی" else "Start Voice Command"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }

                    IconButton(
                        onClick = { controller.stopSpeaking() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(VoidemSurfaceElevated)
                            .testTag("voice_stop_tts_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = if (isPersian) "توقف خوانش" else "Stop playback",
                            tint = VoidemWarning
                        )
                    }
                }

                if (voiceState.partialTranscript.isNotBlank() || voiceState.lastFinalTranscript.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemBackground,
                        border = if (com.example.ui.theme.L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (voiceState.partialTranscript.isNotBlank()) {
                                    voiceState.partialTranscript
                                } else {
                                    "«${voiceState.lastFinalTranscript}»"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            voiceState.lastDetectedCommand?.let { cmd ->
                                VoidemBadge(
                                    text = if (isPersian) cmd.intentType.labelFa else cmd.intentType.labelEn,
                                    color = VoidemSuccess
                                )
                            }
                            if (voiceState.lastSpokenReply.isNotBlank()) {
                                Text(
                                    text = voiceState.lastSpokenReply,
                                    color = VoidemNeonCyan,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }

                if (!voiceState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = voiceState.errorMessage,
                        color = VoidemDanger,
                        fontSize = 11.sp,
                        fontFamily = AppFontFamily
                    )
                }
            }
        }
    }
}

@Composable
fun NativeAndroidSurfacesAndBackupCard(
    state: MainUiState,
    zipReport: VaultZipOperationReport,
    nightlyState: NightlyMaintenanceUiState,
    onExportZipToUri: (android.net.Uri) -> Unit,
    onImportZipFromUri: (android.net.Uri) -> Unit,
    onToggleNightlySchedule: (Boolean) -> Unit,
    onRunNightlyNow: () -> Unit,
    onRefreshAndroidWidget: () -> Unit,
    onShareQuickSummary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isFa = state.isPersian
    val isDark = state.isDarkTheme

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportZipToUri(uri)
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportZipFromUri(uri)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("native_android_surfaces_backup_card"),
        shape = RoundedCornerShape(20.dp),
        color = VoidemSurface,
        border = if (isDark) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(VoidemPrimaryAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Backup,
                            contentDescription = if (isFa) "پشتیبان کامل" else "Full Backup",
                            tint = VoidemPrimaryAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isFa) "پشتیبان‌گیری کامل، بازیابی و نگهداری خودکار" else "Full Backup, Restore & Maintenance",
                            color = VoidemPrimaryText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isFa) "یادداشت‌ها، مهارت‌ها، گفتگوها و پروژه‌ها در یک فایل امن" else "Notes, skills, chats & projects in one portable ZIP",
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }

            // 1. SAF Portable Full ZIP Export & Restore
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { exportZipLauncher.launch("deven_full_backup.zip") },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("vault_export_zip_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isFa) "پشتیبان کامل ZIP" else "Export Full ZIP",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                        }
                        .testTag("vault_import_zip_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated,
                    border = if (isDark) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null,
                            tint = VoidemSecondaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFa) "بازیابی ZIP" else "Restore ZIP",
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }

            if (onShareQuickSummary != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onShareQuickSummary() }
                        .testTag("vault_share_markdown_summary_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated,
                    border = if (isDark) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = VoidemSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isFa) "اشتراک‌گذاری سریع گزارش متنی فضای کار" else "Quick Share Workspace Markdown Summary",
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }

            Text(
                text = if (isFa) zipReport.summaryFa else zipReport.summaryEn,
                color = if (zipReport.success) VoidemSuccess else VoidemSecondaryText,
                fontSize = 11.5.sp,
                fontFamily = AppFontFamily,
                lineHeight = 18.sp
            )

            HorizontalDivider(color = VoidemBorderSubtle.copy(alpha = 0.55f), thickness = 0.5.dp)

            // 2. WorkManager Nightly Charging + Wi-Fi Maintenance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.NightlightRound,
                        contentDescription = if (isFa) "نگهداری شبانه" else "Nightly Maintenance",
                        tint = VoidemWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isFa) "بهینه‌سازی خودکار شبانه (هنگام شارژ)" else "Nightly Auto-Maintenance (Charging)",
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isFa) nightlyState.lastRunSummaryFa else nightlyState.lastRunSummaryEn,
                            color = VoidemSecondaryText,
                            fontSize = 10.5.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
                Switch(
                    checked = nightlyState.isScheduled,
                    onCheckedChange = onToggleNightlySchedule,
                    modifier = Modifier.testTag("nightly_workmanager_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidemOnAccent,
                        checkedTrackColor = VoidemSuccess
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onRunNightlyNow() }
                        .testTag("run_nightly_worker_now_button"),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurfaceElevated,
                    border = if (isDark) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = VoidemWarning, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFa) "پاک‌سازی فوری" else "Optimize Now",
                            color = VoidemPrimaryText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onRefreshAndroidWidget() }
                        .testTag("refresh_home_widget_button"),
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurfaceElevated,
                    border = if (isDark) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Widgets, contentDescription = null, tint = VoidemPrimaryAccent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFa) "به‌روزرسانی ویجت" else "Sync Widget",
                            color = VoidemPrimaryText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}
