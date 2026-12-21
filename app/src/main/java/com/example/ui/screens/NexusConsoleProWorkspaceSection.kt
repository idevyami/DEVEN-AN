package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.CloudSyncStateSnapshot
import com.example.models.AppScreen
import com.example.models.MainUiState
import com.example.models.WorkspaceProject
import com.example.nativeops.NightlyMaintenanceUiState
import com.example.nativeops.VaultZipOperationReport
import com.example.ui.components.CloudSyncAndAuthHubCard
import com.example.ui.components.LiveErrorStrip
import com.example.ui.components.LiveTelemetryAnalyticsChartsCard
import com.example.ui.components.NativeAndroidSurfacesAndBackupCard
import com.example.ui.components.SimulationOriginBadge
import com.example.ui.components.TelemetryHistorySample
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemPanel
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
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
import com.example.viewmodel.MainViewModel

internal data class FastCommandAction(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val subtitleFa: String,
    val subtitleEn: String,
    val icon: ImageVector,
    val accent: Color,
    val isSimulated: Boolean = false,
    val onExecute: () -> Unit
)

@Composable
internal fun NexusConsoleProOperationsContent(
    state: MainUiState,
    activeProject: WorkspaceProject,
    cloudSyncState: CloudSyncStateSnapshot,
    zipBackupReport: VaultZipOperationReport,
    nightlyState: NightlyMaintenanceUiState,
    telemetryHistory: List<TelemetryHistorySample>,
    isPersian: Boolean,
    context: Context,
    viewModel: MainViewModel
) {
    val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
    UnifiedOmniSyncDashboardCard(
        state = state,
        onRunOmniSync = {
            viewModel.runUnifiedTenSubsystemOmniSyncAndOptimize(context = context)
        }
    )

    CloudSyncAndAuthHubCard(
        state = state,
        cloudState = cloudSyncState,
        onAuthUserChanged = { uid, email, name ->
            viewModel.onGoogleAuthUserChanged(context, uid, email, name)
        },
        onPushWorkspaceToCloud = { viewModel.pushWorkspaceToFirestoreCloud(context) },
        onAuthError = { msg -> viewModel.onCloudAuthError(msg) },
        onStopCloudListeners = { viewModel.stopCloudSyncListeners() }
    )

    LiveTelemetryAnalyticsChartsCard(
        state = state,
        history = telemetryHistory
    )

    NativeAndroidSurfacesAndBackupCard(
        state = state,
        zipReport = zipBackupReport,
        nightlyState = nightlyState,
        onExportZipToUri = { uri -> viewModel.exportVaultToZipUri(context, uri) },
        onImportZipFromUri = { uri -> viewModel.importVaultFromZipUri(context, uri) },
        onToggleNightlySchedule = { enabled -> viewModel.toggleNightlyWorkManager(context, enabled) },
        onRunNightlyNow = { viewModel.runNightlyWorkManagerNow(context) },
        onRefreshAndroidWidget = { viewModel.refreshAndroidHomeWidget(context) }
    )

    VoidemPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nexus_live_widgets_dashboard_panel"),
        accentColor = VoidemNeonCyan
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) {
                            "میز فرمان زنده نکسوس و گزارش‌گیر رسمی PDF/HTML"
                        } else {
                            "Unified Live Telemetry Widgets & Native PDF/HTML Studio"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) {
                            "پایش همزمان وظایف، ایندکس SQLite FTS4، منابع سخت‌افزاری، پشتیبان رمزنگاری‌شده و خروجی گزارش"
                        } else {
                            "Real-time workspace metrics, SQLite FTS4 index, hardware telemetry & native PDF/HTML export"
                        },
                        color = VoidemSecondaryText,
                        fontSize = 10.sp,
                        fontFamily = AppFontFamily
                    )
                }
                VoidemBadge(
                    text = "LIVE DESK",
                    color = VoidemNeonCyan
                )
            }

            // 4 Live Interactive Widget Tiles
            val completedTasksCount = activeProject.tasks.count { it.isCompleted }
            val totalTasksCount = activeProject.tasks.size.coerceAtLeast(1)
            val enabledWatchers = state.scheduledAutomationJobs.count { it.isEnabled }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { viewModel.selectScreen(AppScreen.PROJECTS) },
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = if (isPersian) "پیشرفت پروژه" else "Project Tasks",
                            color = VoidemSecondaryText,
                            fontSize = 9.sp,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = "$completedTasksCount / $totalTasksCount",
                            color = VoidemPrimaryAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = MonoFontFamily
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { viewModel.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT) },
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = if (isPersian) "خزانه و پشتیبان" else "Vault & AES",
                            color = VoidemSecondaryText,
                            fontSize = 9.sp,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = "${state.obsidianNotes.size} MD • ${state.encryptedBackups.size} BAK",
                            color = VoidemSuccess,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = MonoFontFamily
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { viewModel.refreshDeviceHardwareTelemetry() },
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = if (isPersian) "سخت‌افزار و پایش" else "HW & Watchers",
                            color = VoidemSecondaryText,
                            fontSize = 9.sp,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = "${state.deviceHardwareTelemetry.batteryPercent}% • ${enabledWatchers} CRON",
                            color = VoidemWarning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
            }

            // Native PDF & HTML Report Generator Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { viewModel.exportExecutivePdfAndHtmlReport() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_pdf_html_report_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemNeonCyan,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) {
                            "تولید گزارش رسمی PDF و داشبورد HTML"
                        } else {
                            "Generate Native PDF & HTML Report"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }

                OutlinedButton(
                    onClick = { viewModel.exportFullWorkspaceZipAndReport() },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VoidemPrimaryAccent)
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = VoidemPrimaryAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "ZIP",
                        color = VoidemPrimaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily
                    )
                }

                OutlinedButton(
                    onClick = { viewModel.toggleExecutiveReportPreview() },
                    modifier = Modifier.testTag("toggle_report_preview_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VoidemNeonCyan)
                ) {
                    Text(
                        text = if (isPersian) "پیش‌نمایش" else "Preview",
                        color = VoidemNeonCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }

            // SQLite WAL & LRU Cache Profiler + 5-Stage Pipeline
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wal_lru_profiler_strip"),
                shape = RoundedCornerShape(10.dp),
                color = VoidemSurfaceElevated,
                border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val perf = state.performanceTelemetry
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPersian) {
                                "پروفایلر سرعت SQLite WAL و کش حافظه (LRU)"
                            } else {
                                "SQLite WAL + Smart LRU Query Cache Profiler"
                            },
                            color = VoidemNeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        VoidemBadge(
                            text = "${perf.profilerGrade} • HIT ${perf.cacheHitRatioPercent}%",
                            color = VoidemSuccess
                        )
                    }

                    Text(
                        text = "WAL=${perf.sqliteWalEnabled} (${perf.sqliteSyncMode}) | Avg Query=${perf.avgQueryLatencyMicros}μs | Cache=${perf.lruCacheEntriesCount}/${perf.lruCacheMaxCapacity} | Safe Checkpoints=${perf.safeRestorePointsCount}",
                        color = VoidemSecondaryText,
                        fontSize = 9.sp,
                        fontFamily = MonoFontFamily
                    )

                    Button(
                        onClick = { viewModel.runSeamlessEndToEndPipelineWithLiveGemini(state.commandInput) },
                        enabled = !livePipelineState.seamlessPipelineLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("run_seamless_pipeline_button"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemPrimaryAccent,
                            contentColor = Color.White
                        )
                    ) {
                        if (livePipelineState.seamlessPipelineLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = if (livePipelineState.seamlessPipelineLoading) {
                                if (isPersian) "در حال اجرای پایپ‌لاین ۵ مرحله‌ای با Gemini 4..." else "Running 5-Stage Live Gemini 4 Pipeline..."
                            } else {
                                if (isPersian) {
                                    "اجرای زنجیره یکپارچه ۵ مرحله‌ای با Gemini 4 زنده (شورا ← پرامپت ← خزانه ← تسک)"
                                } else {
                                    "Run Live Gemini 4 5-Stage Pipeline (Council -> Forge -> Vault -> Tasks)"
                                }
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                    }

                    livePipelineState.seamlessPipelineError?.let { errMsg ->
                        LiveErrorStrip(
                            message = errMsg,
                            testTag = "seamless_pipeline_error_banner",
                            onRetry = { viewModel.runSeamlessEndToEndPipelineWithLiveGemini(state.commandInput) },
                            retryLabel = if (isPersian) "تلاش مجدد" else "Retry",
                            retryTestTag = "seamless_pipeline_retry_button"
                        )
                    }

                    state.latestSeamlessPipelineRun?.let { run ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seamless_pipeline_result_card"),
                            shape = RoundedCornerShape(8.dp),
                            color = VoidemSurfaceElevated,
                            border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isPersian) run.summaryFa else run.summaryEn,
                                    color = VoidemSuccess,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                run.stages.forEach { st ->
                                    Text(
                                        text = "• [${st.stageOrder}/5 ${st.subsystemBadge}] ${if (isPersian) st.titleFa else st.titleEn} (${st.latencyMs}ms)",
                                        color = VoidemPrimaryText,
                                        fontSize = 9.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }

            state.latestExecutiveReport?.let { rep ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("executive_report_result_banner"),
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isPersian) rep.summaryFa else rep.summaryEn,
                            color = VoidemSuccess,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = "PDF (${rep.pdfBytes} B): ${rep.pdfFilePath.substringAfterLast("/")}\nHTML (${rep.htmlBytes} B): ${rep.htmlFilePath.substringAfterLast("/")}",
                            color = VoidemSecondaryText,
                            fontSize = 10.sp,
                            fontFamily = MonoFontFamily
                        )
                        if (state.isExecutiveReportPreviewVisible) {
                            HorizontalDivider(color = VoidemBorderSubtle)
                            Text(
                                text = if (isPersian) {
                                    "پیش‌نمایش تعاملی گزارش اجرایی (${rep.generatedAt}):\n• وضعیت هسته: SQLite WAL=${state.performanceTelemetry.sqliteWalEnabled} | سلامت خودترمیم‌گر=${state.selfHealingReport.integrityScorePercent}%\n• نوت‌های خزانه: ${state.obsidianNotes.size} فایل | پروژه‌ها: ${state.projects.size} | پشتیبان‌های AES-256: ${state.encryptedBackups.size}"
                                } else {
                                    "Interactive Executive Report Preview (${rep.generatedAt}):\n• Core Engine: SQLite WAL=${state.performanceTelemetry.sqliteWalEnabled} | Self-Healing Integrity=${state.selfHealingReport.integrityScorePercent}%\n• Vault Notes: ${state.obsidianNotes.size} files | Projects: ${state.projects.size} | AES-256 Backups: ${state.encryptedBackups.size}"
                                },
                                color = VoidemNeonCyan,
                                fontSize = 10.sp,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.testTag("executive_report_interactive_preview")
                            )
                        }
                    }
                }
            }

            // Floating Quick-Command HUD & Live Bottleneck Analyzer (Developer Diagnostics)
            if (state.isDeveloperDiagnosticsEnabled) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("floating_quick_command_hud"),
                shape = RoundedCornerShape(10.dp),
                color = VoidemSurfaceElevated,
                border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val btl = state.bottleneckDiagnostic
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPersian) {
                                "پنل فرماندهی شناور سریع + تحلیلگر زنده گلوگاه‌های سیستم"
                            } else {
                                "Floating Quick-Command HUD + Live Bottleneck Analyzer"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SimulationOriginBadge(
                                isPersian = isPersian,
                                labelOverride = if (isPersian) "تست استرس آزمایشی" else "SIMULATED STRESS",
                                testTag = "sim_badge_nexus_stress_sim"
                            )
                            VoidemBadge(
                                text = "EFFICIENCY ${btl.overallEfficiencyPercent}%",
                                color = VoidemSuccess
                            )
                        }
                    }

                    Text(
                        text = if (isPersian) btl.activeHotspotFa else btl.activeHotspotEn,
                        color = VoidemNeonCyan,
                        fontSize = 9.sp,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = "Fastest: ${btl.fastestSubsystemBadge} | Slowest: ${btl.slowestSubsystemBadge}",
                        color = VoidemSecondaryText,
                        fontSize = 9.sp,
                        fontFamily = MonoFontFamily
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.runInAppCodeAndUnitTestSandbox() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hud_run_sandbox_button"),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, VoidemNeonCyan),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isPersian) "تست سندباکس" else "Sandbox",
                                color = VoidemNeonCyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.runHybridSemanticSearchAndClustering() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hud_semantic_cluster_button"),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, VoidemPrimaryAccent),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isPersian) "خوشه‌بندی معنایی" else "Semantic",
                                color = VoidemPrimaryAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.runMcpAndCouncilStressSimulation() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hud_stress_sim_button"),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, VoidemWarning),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isPersian) "تست استرس" else "Stress Sim",
                                color = VoidemWarning,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.runLiveSecurityAndPrivacyAudit(true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hud_security_audit_button"),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, VoidemSuccess),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isPersian) "ممیزی امنیت" else "Sec Audit",
                                color = VoidemSuccess,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
            }
        }
    }

    // Master System Coherence, Modular Organizer & Time-Travel Timeline
    val coherence = state.masterCoherenceReport
    val compaction = state.storageCompactionReport
    val activeCategory = state.workspaceCategoryFilter
    val isAllCollapsed = state.collapsedModuleIds.size >= 4
    VoidemPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("master_system_coherence_hub"),
        accentColor = VoidemNeonCyan
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPersian) {
                            "🌐 مرکز یکپارچگی، سامان‌دهی ماژولار و بهینه‌ساز جامع کل سیستم"
                        } else {
                            "🌐 Master System Coherence, Modular Organizer & 1-Tap Harmonizer"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                    Text(
                        text = if (isPersian) coherence.summaryFa else coherence.summaryEn,
                        color = VoidemSecondaryText,
                        fontSize = 9.sp,
                        fontFamily = AppFontFamily
                    )
                }
                VoidemBadge(
                    text = "COHERENCE ${coherence.overallCoherencePercent}%",
                    color = VoidemSuccess
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoidemBadge(
                    text = "ALIGNED ${coherence.alignedSubsystemsCount}/${coherence.totalSubsystemsCount}",
                    color = VoidemNeonCyan,
                    modifier = Modifier.weight(1f)
                )
                VoidemBadge(
                    text = "SEQ #${coherence.activeSyncSequence}",
                    color = VoidemPrimaryAccent,
                    modifier = Modifier.weight(1f)
                )
                VoidemBadge(
                    text = coherence.statusBadge.take(18),
                    color = VoidemSuccess,
                    modifier = Modifier.weight(1f)
                )
            }

            val categories = listOf(
                "ALL" to (if (isPersian) "همه (۱۰)" else "All (10)"),
                "EXECUTION" to (if (isPersian) "اجرایی (۴)" else "Exec (4)"),
                "DATA_ANALYTICS" to (if (isPersian) "داده (۳)" else "Data (3)"),
                "SECURITY_OPS" to (if (isPersian) "امنیت (۳)" else "Sec (3)")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                categories.forEach { (catKey, catLabel) ->
                    val selected = activeCategory == catKey
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.setWorkspaceModuleCategoryFilter(catKey) }
                            .testTag("module_filter_chip_$catKey"),
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) VoidemNeonCyan.copy(alpha = 0.22f) else VoidemSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) VoidemNeonCyan else VoidemBorderSubtle
                        )
                    ) {
                        Text(
                            text = catLabel,
                            color = if (selected) VoidemNeonCyan else VoidemSecondaryText,
                            fontSize = 9.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = { viewModel.expandOrCollapseAllModules(!isAllCollapsed) },
                    modifier = Modifier.testTag("toggle_collapse_all_modules_button"),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, VoidemSecondaryAccent),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isAllCollapsed) {
                            if (isPersian) "باز کردن" else "Expand"
                        } else {
                            if (isPersian) "جمع کردن" else "Collapse"
                        },
                        color = VoidemSecondaryAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }

            if (compaction.sqliteVacuumExecuted) {
                Text(
                    text = "SQLite VACUUM + WAL (${compaction.walCheckpointStatus}) • Freed ${compaction.bytesReclaimed / 1024} KB • Deduped ${compaction.duplicateNotesRemoved} Notes & ${compaction.duplicateTasksRemoved} Tasks (${compaction.durationMs}ms)",
                    color = VoidemNeonCyan,
                    fontSize = 8.sp,
                    fontFamily = MonoFontFamily
                )
            }

            val manifest = state.workspaceIntegrityManifest
            Text(
                text = "🔐 ${manifest.verifiedSubsystemsDigestSummary} • Orphan WikiLinks Resolved: ${manifest.orphanWikiLinksAutoResolvedCount}",
                color = VoidemSuccess,
                fontSize = 8.sp,
                fontFamily = MonoFontFamily
            )

            Button(
                onClick = { viewModel.runMasterSystemHarmonizeAndVacuum() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_master_harmonize_vacuum_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoidemNeonCyan,
                    contentColor = VoidemOnAccent
                )
            ) {
                Text(
                    text = if (isPersian) {
                        "⚡ هماهنگ‌سازی سراسری زیرسیستم‌ها + حذف تکراری‌ها + SQLite VACUUM"
                    } else {
                        "⚡ 1-Tap Harmonize All Subsystems + Deduplicate + SQLite VACUUM"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = AppFontFamily
                )
            }

            HorizontalDivider(color = VoidemBorderSubtle)

            val timeline = state.timeTravelTimeline
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("time_travel_timeline_panel"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPersian) {
                            "⏳ تایم‌لاین تعاملی و بازپخش تاریخچه تصمیمات (Time-Travel)"
                        } else {
                            "⏳ Interactive Time-Travel Decision & State Replay Timeline"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                    VoidemBadge(
                        text = "${timeline.size} SNAPSHOTS",
                        color = VoidemSecondaryAccent
                    )
                }

                timeline.take(3).forEach { snap ->
                    val isActiveSnap = snap.id == state.activeTimeTravelSnapshotId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isActiveSnap) VoidemSecondaryAccent.copy(alpha = 0.16f) else VoidemSurface)
                            .border(
                                1.dp,
                                if (isActiveSnap) VoidemSecondaryAccent else VoidemBorderSubtle,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { viewModel.replayAndRestoreTimeTravelSnapshot(snap.id) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${snap.sequenceOrder} ${if (isPersian) snap.eventLabelFa else snap.eventLabelEn}",
                                color = VoidemPrimaryText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily
                            )
                            Text(
                                text = "SHA256:${snap.sha256StateDigest.take(8)} • Notes:${snap.notesCount} • Tasks:${snap.tasksCount} • ${snap.activePromptVersion}",
                                color = VoidemSecondaryText,
                                fontSize = 8.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                        Text(
                            text = if (isActiveSnap) "ACTIVE" else "REPLAY",
                            color = if (isActiveSnap) VoidemSuccess else VoidemNeonCyan,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = MonoFontFamily
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.captureTimeTravelCheckpoint() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("capture_time_travel_point_button"),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, VoidemSecondaryAccent),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isPersian) "ثبت نقطه زمانی جدید" else "Capture Time-Point",
                            color = VoidemSecondaryAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val targetId = timeline.firstOrNull()?.id ?: ""
                            if (targetId.isNotBlank()) {
                                viewModel.replayAndRestoreTimeTravelSnapshot(targetId)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("replay_time_travel_point_button"),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, VoidemSuccess),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isPersian) "بازپخش و مقایسه" else "Replay & Compare",
                            color = VoidemSuccess,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.nexusConsoleFastCommandDeckItems(
    isPersian: Boolean,
    commandSearchQuery: String,
    onCommandSearchQueryChange: (String) -> Unit,
    fastActions: List<FastCommandAction>,
    isDeveloperDiagnosticsEnabled: Boolean = false
) {
    item {
        OutlinedTextField(
            value = commandSearchQuery,
            onValueChange = onCommandSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = if (isPersian) "جستجوی سریع دستور یا ابزار (مثلاً: شورا، پرامپت، وظیفه)..." else "Filter commands or tools (e.g., council, prompt, task)...",
                    color = VoidemMutedText,
                    fontSize = 12.sp,
                    fontFamily = AppFontFamily
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = VoidemPrimaryAccent,
                    modifier = Modifier.size(18.dp)
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = VoidemPrimaryAccent,
                unfocusedBorderColor = VoidemBorderSubtle,
                focusedContainerColor = VoidemSurface,
                unfocusedContainerColor = VoidemSurface
            )
        )
    }

    val filteredFastActions = fastActions.filter {
        (isDeveloperDiagnosticsEnabled || !it.isSimulated) &&
            (commandSearchQuery.isBlank() ||
                it.titleFa.contains(commandSearchQuery, ignoreCase = true) ||
                it.titleEn.contains(commandSearchQuery, ignoreCase = true) ||
                it.subtitleFa.contains(commandSearchQuery, ignoreCase = true) ||
                it.subtitleEn.contains(commandSearchQuery, ignoreCase = true))
    }

    items(filteredFastActions, key = { it.id }) { act ->
        VoidemPanel(
            modifier = Modifier.fillMaxWidth(),
            accentColor = act.accent,
            onClick = act.onExecute
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(act.accent.copy(alpha = 0.15f))
                            .border(1.dp, act.accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = act.icon,
                            contentDescription = null,
                            tint = act.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isPersian) act.titleFa else act.titleEn,
                            color = VoidemPrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isPersian) act.subtitleFa else act.subtitleEn,
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                        if (act.isSimulated) {
                            Spacer(modifier = Modifier.height(4.dp))
                            SimulationOriginBadge(
                                isPersian = isPersian,
                                testTag = "sim_badge_fast_${act.id}"
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                VoidemBadge(
                    text = if (isPersian) "اجرا" else "RUN",
                    color = act.accent
                )
            }
        }
    }
}

internal fun LazyListScope.nexusConsoleGuidedStudioItems(
    isPersian: Boolean,
    activeProjectName: String,
    guidedStep: Int,
    selectedGoalIndex: Int,
    selectedTeamIndex: Int,
    onGuidedStepChange: (Int) -> Unit,
    onSelectedGoalChange: (Int) -> Unit,
    onSelectedTeamChange: (Int) -> Unit,
    onLaunchGoal: (String) -> Unit
) {
    item {
        val goals = if (isPersian) {
            listOf(
                "طراحی معماری و بررسی فنی پروژه",
                "نگارش و بهینه‌سازی پرامپت حرفه‌ای",
                "بررسی امنیت و پایداری سیستم",
                "خرد کردن پروژه به وظایف گام‌به‌گام"
            )
        } else {
            listOf(
                "Architecture Design & Technical Audit",
                "Craft & Optimize Engineering Prompt",
                "Security & System Reliability Review",
                "Decompose Project into Actionable Tasks"
            )
        }

        val teams = if (isPersian) {
            listOf(
                "شورای کامل ۹ مدل هوش مصنوعی (هم‌فکری جامع)",
                "تیم سریع ۶ هسته‌ای (اجرای موازی و فوری)",
                "کامپایلر استودیوی پرامپت + حافظه پروژه"
            )
        } else {
            listOf(
                "Full 9-App AI Council (Deep Consensus)",
                "Fast 6-Node Parallel Matrix (Rapid Execution)",
                "Prompt Studio Compiler + Project Memory"
            )
        }

        VoidemPanel(
            modifier = Modifier.fillMaxWidth(),
            accentColor = VoidemPrimaryAccent
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        1 to (if (isPersian) "۱. انتخاب هدف" else "1. Pick Goal"),
                        2 to (if (isPersian) "۲. انتخاب تیم" else "2. Pick Team"),
                        3 to (if (isPersian) "۳. تایید و اجرا" else "3. Launch")
                    ).forEach { (stepNum, stepTitle) ->
                        val isCurrent = guidedStep == stepNum
                        val isDone = guidedStep > stepNum
                        val c = when {
                            isCurrent -> VoidemPrimaryAccent
                            isDone -> VoidemSuccess
                            else -> VoidemMutedText
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 3.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onGuidedStepChange(stepNum) },
                            shape = RoundedCornerShape(10.dp),
                            color = c.copy(alpha = if (isCurrent) 0.18f else 0.08f),
                            border = BorderStroke(1.dp, c.copy(alpha = if (isCurrent) 0.6f else 0.25f))
                        ) {
                            Text(
                                text = stepTitle,
                                color = c,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle)

                when (guidedStep) {
                    1 -> {
                        Text(
                            text = if (isPersian) "گام اول: چه کاری می‌خواهید انجام دهید؟" else "Step 1: What would you like to accomplish?",
                            color = VoidemPrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        goals.forEachIndexed { idx, g ->
                            val sel = selectedGoalIndex == idx
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectedGoalChange(idx) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) VoidemPrimaryAccent.copy(alpha = 0.16f) else VoidemSurfaceElevated,
                                border = BorderStroke(1.dp, if (sel) VoidemPrimaryAccent else VoidemBorderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (sel) VoidemPrimaryAccent else VoidemMutedText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = g,
                                        color = VoidemPrimaryText,
                                        fontSize = 13.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = { onGuidedStepChange(2) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Text(
                                text = if (isPersian) "ادامه به گام دوم (انتخاب تیم)" else "Next: Select AI Team",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                    2 -> {
                        Text(
                            text = if (isPersian) "گام دوم: کدام تیم هوشمند این کار را انجام دهد؟" else "Step 2: Which AI team should handle this?",
                            color = VoidemPrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        teams.forEachIndexed { idx, t ->
                            val sel = selectedTeamIndex == idx
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectedTeamChange(idx) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) VoidemSecondaryAccent.copy(alpha = 0.18f) else VoidemSurfaceElevated,
                                border = BorderStroke(1.dp, if (sel) VoidemSecondaryAccent else VoidemBorderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Group,
                                        contentDescription = null,
                                        tint = if (sel) VoidemSecondaryAccent else VoidemMutedText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = t,
                                        color = VoidemPrimaryText,
                                        fontSize = 13.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                        fontFamily = AppFontFamily
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onGuidedStepChange(1) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "گام قبلی" else "Back",
                                    color = VoidemSecondaryText,
                                    fontFamily = AppFontFamily
                                )
                            }
                            Button(
                                onClick = { onGuidedStepChange(3) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemPrimaryAccent,
                                    contentColor = VoidemOnAccent
                                )
                            ) {
                                Text(
                                    text = if (isPersian) "ادامه به بازبینی" else "Next: Review",
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = if (isPersian) "گام سوم: خلاصه تنظیمات آماده اجرا" else "Step 3: Ready to Launch",
                            color = VoidemPrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = VoidemSurfaceElevated,
                            border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "هدف انتخاب‌شده: ${goals[selectedGoalIndex]}" else "Selected Goal: ${goals[selectedGoalIndex]}",
                                    color = VoidemPrimaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = if (isPersian) "تیم پردازشی: ${teams[selectedTeamIndex]}" else "Selected Team: ${teams[selectedTeamIndex]}",
                                    color = VoidemNeonCyan,
                                    fontSize = 12.sp,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = if (isPersian) "پروژه هدف: $activeProjectName" else "Target Project: $activeProjectName",
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onGuidedStepChange(2) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = if (isPersian) "ویرایش" else "Back",
                                    color = VoidemSecondaryText,
                                    fontFamily = AppFontFamily
                                )
                            }
                            Button(
                                onClick = { onLaunchGoal(goals[selectedGoalIndex]) },
                                modifier = Modifier.weight(2f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidemSuccess,
                                    contentColor = VoidemOnAccent
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPersian) "شروع اجرای هوشمند" else "Launch Guided Execution",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
