package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.MainUiState
import com.example.ui.components.LiveErrorStrip
import com.example.ui.components.LiveGeminiBadge
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemPanel
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning
import com.example.viewmodel.MainViewModel

internal fun LazyListScope.forgeAdvancedDiagnosticsItems(
    state: MainUiState,
    viewModel: MainViewModel,
    isPersian: Boolean
) {
    // 3-Stage Chained Prompt Debugger & Live Gemini 4 Verifier
    item {
        val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
        VoidemPanel(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chained_prompt_debugger_panel"),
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
                                "دیباگر زنجیره‌ای ۳ مرحله‌ای پرامپت (Gemini 4 زنده)"
                            } else {
                                "3-Stage Chained Prompt Debugger (Live Gemini 4)"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "۱. استخراج مشخصات ← ۲. سنتز کد Kotlin/Compose ← ۳. ممیزی خودکار با Gemini 4"
                            } else {
                                "Stage 1: Spec Extraction -> Stage 2: Code Synthesis -> Stage 3: Live Gemini 4 Audit"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 10.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    VoidemBadge(
                        text = if (livePipelineState.lastAiUsedFallback) {
                            "FAILOVER • ${state.promptChainSteps.sumOf { it.codeAssertions.size }} CHECKS"
                        } else {
                            "GEMINI 4 • ${state.promptChainSteps.sumOf { it.codeAssertions.size }} CHECKS"
                        },
                        color = if (livePipelineState.lastAiUsedFallback) VoidemWarning else VoidemSuccess
                    )
                }

                Button(
                    onClick = {
                        viewModel.runChainedPromptWithLiveGemini(state.forgeDirectiveInput)
                    },
                    enabled = !livePipelineState.promptChainLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("run_chained_prompt_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemNeonCyan,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    if (livePipelineState.promptChainLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = VoidemOnAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (livePipelineState.promptChainLoading) {
                            if (isPersian) "در حال اجرای زنجیره زنده با Gemini 4..." else "Running 3-Stage Live Gemini 4 Chain..."
                        } else {
                            if (isPersian) {
                                "اجرای زنجیره ۳ مرحله‌ای پرامپت با Gemini 4 زنده"
                            } else {
                                "Run 3-Stage Prompt Chain with Live Gemini 4"
                            }
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }

                livePipelineState.promptChainError?.let { errMsg ->
                    LiveErrorStrip(
                        message = errMsg,
                        testTag = "prompt_chain_error_banner",
                        onRetry = { viewModel.runChainedPromptWithLiveGemini(state.forgeDirectiveInput) },
                        retryLabel = if (isPersian) "تلاش مجدد" else "Retry",
                        retryTestTag = "prompt_chain_retry_button"
                    )
                }

                state.promptChainSteps.forEach { step ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (step.passedAllChecks) VoidemSuccess.copy(alpha = 0.45f) else VoidemWarning
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPersian) step.titleFa else step.titleEn,
                                    color = VoidemNeonCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = "${step.latencyMs}ms • ${step.tokensEstimated} tok",
                                    color = VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Text(
                                text = step.synthesizedOutput,
                                color = VoidemPrimaryText,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily,
                                lineHeight = 15.sp
                            )
                            step.codeAssertions.forEach { assertion ->
                                Text(
                                    text = "✓ $assertion",
                                    color = VoidemSuccess,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Live Gemini 4 Benchmark Matrix + Live Diff + Sandbox + Live Auto-Refactor + Live Compressor + JSON Schema
    item {
        val liveForgeState by viewModel.liveForgeState.collectAsStateWithLifecycle()
        val livePipelineState by viewModel.livePipelineState.collectAsStateWithLifecycle()
        VoidemPanel(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("multi_model_benchmark_panel"),
            accentColor = VoidemPrimaryAccent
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
                                "مقایسه و بنچمارک زنده مدل‌های Gemini"
                            } else {
                                "Live Gemini 4 Head-to-Head Model Benchmark"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "اندازه‌گیری واقعی تاخیر (ms)، سرعت (tok/s) و کیفیت پاسخ بین Gemini 4 و Gemini 3.5 Flash-Lite"
                            } else {
                                "Real timed latency (ms), throughput (tok/s) & quality across Gemini 4 vs Gemini 3.5 Flash-Lite"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 10.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    LiveGeminiBadge(
                        isPersian = isPersian,
                        isStreaming = liveForgeState.isBenchmarkLoading,
                        usedFallback = livePipelineState.lastAiUsedFallback,
                        testTag = "forge_live_benchmark_badge"
                    )
                }

                Button(
                    onClick = {
                        viewModel.runLiveForgeModelBenchmark(state.forgeDirectiveInput)
                    },
                    enabled = !liveForgeState.isBenchmarkLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("run_model_benchmark_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemPrimaryAccent,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    if (liveForgeState.isBenchmarkLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = VoidemOnAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (liveForgeState.isBenchmarkLoading) {
                            if (isPersian) "در حال اجرای بنچمارک زنده روی Gemini..." else "Running Live Gemini Head-to-Head..."
                        } else {
                            if (isPersian) {
                                "اجرای بنچمارک زنده (Gemini 4 در برابر Gemini 3.5 Flash-Lite)"
                            } else {
                                "Run Live Benchmark (Gemini 4 vs Gemini 3.5 Flash-Lite)"
                            }
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                }

                liveForgeState.benchmarkError?.let { benchErr ->
                    LiveErrorStrip(
                        message = benchErr,
                        testTag = "forge_benchmark_error_banner",
                        onRetry = { viewModel.runLiveForgeModelBenchmark(state.forgeDirectiveInput) },
                        retryLabel = if (isPersian) "تلاش مجدد" else "Retry",
                        retryTestTag = "forge_benchmark_retry_button"
                    )
                }

                state.modelBenchmarks.forEachIndexed { idx, bench ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (idx == 0) VoidemSuccess.copy(alpha = 0.6f) else VoidemBorderSubtle
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${idx + 1} ${bench.modelName} (${bench.providerBadge})",
                                    color = if (idx == 0) VoidemSuccess else VoidemPrimaryText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily
                                )
                                VoidemBadge(
                                    text = "SCORE ${bench.overallRankScore}%",
                                    color = if (idx == 0) VoidemSuccess else VoidemNeonCyan
                                )
                            }
                            Text(
                                text = "Latency: ${bench.latencyMs}ms | Speed: ${bench.tokensPerSecond} tok/s | AST Code Score: ${bench.codeVerificationScore}%",
                                color = VoidemSecondaryText,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                            Text(
                                text = if (isPersian) bench.strengthsFa else bench.strengthsEn,
                                color = VoidemPrimaryText,
                                fontSize = 10.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle)

                // Live Code & Prompt Unified Diff Viewer
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_diff_viewer_panel"),
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val diff = state.liveDiffComparison
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPersian) {
                                        "مقایسه‌گر زنده تغییرات پرامپت و کد (Live LCS Diff Viewer)"
                                    } else {
                                        "Live Code & Prompt LCS Unified Diff Viewer"
                                    },
                                    color = VoidemNeonCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = "${diff.leftTitle} ➔ ${diff.rightTitle}",
                                    color = VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            VoidemBadge(
                                text = "+${diff.addedLinesCount} / -${diff.removedLinesCount} (${diff.similarityPercent}%)",
                                color = VoidemSuccess
                            )
                        }

                        Button(
                            onClick = { viewModel.computePromptOrCodeLiveDiff() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("compute_live_diff_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemNeonCyan,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "محاسبه و بروزرسانی Diff زنده بین نسخه‌های پرامپت"
                                } else {
                                    "Recompute Live LCS Diff Across Prompt Revisions"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        diff.diffLines.take(10).forEach { line ->
                            val prefix = when (line.diffType) {
                                "ADDED" -> "+ "
                                "REMOVED" -> "- "
                                else -> "  "
                            }
                            val lineColor = when (line.diffType) {
                                "ADDED" -> VoidemSuccess
                                "REMOVED" -> VoidemDanger
                                else -> VoidemSecondaryText
                            }
                            Text(
                                text = "$prefix${line.text}",
                                color = lineColor,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle)

                // In-App Hybrid Script, JSONQuery & Unit-Test Sandbox
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hybrid_script_sandbox_panel"),
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val sbx = state.latestSandboxResult
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPersian) {
                                        "سندباکس اجرای زنده اسکریپت، JSONQuery و تست واحد (In-App Sandbox)"
                                    } else {
                                        "In-App Hybrid Script, JSONQuery & Unit-Test Sandbox"
                                    },
                                    color = VoidemSuccess,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = "${sbx.executionModeBadge} • ${sbx.durationMicros}μs",
                                    color = VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            VoidemBadge(
                                text = if (sbx.allTestsPassed) {
                                    "${sbx.unitAssertions.count { it.passed }}/${sbx.unitAssertions.size} PASS"
                                } else {
                                    "CHECK FAILED"
                                },
                                color = if (sbx.allTestsPassed) VoidemSuccess else VoidemDanger
                            )
                        }

                        OutlinedTextField(
                            value = state.sandboxScriptInput,
                            onValueChange = { viewModel.updateSandboxScriptInput(it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sandbox_script_input"),
                            minLines = 2,
                            maxLines = 4,
                            textStyle = TextStyle(
                                color = VoidemPrimaryText,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily
                            )
                        )

                        Button(
                            onClick = { viewModel.runInAppCodeAndUnitTestSandbox() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("run_sandbox_unit_tests_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSuccess,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "اجرای زنده اسکریپت، استخراج JSONQuery و تست‌های واحد"
                                } else {
                                    "Execute Hybrid Script, JSONQuery & Unit Assertions"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        sbx.stdoutLines.forEach { outLine ->
                            Text(
                                text = outLine,
                                color = VoidemNeonCyan,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                        }

                        sbx.unitAssertions.forEach { assertion ->
                            Text(
                                text = "${if (assertion.passed) "✓ PASS" else "✗ FAIL"} | ${assertion.assertionExpression} -> ${if (isPersian) assertion.detailFa else assertion.detailEn}",
                                color = if (assertion.passed) VoidemSuccess else VoidemDanger,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle)

                // Automated Code Refactoring & Architectural Patch Generator
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("automated_code_refactor_panel"),
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "مولد خودکار پچ‌های بازآرایی کد و بهینه‌سازی معماری (Auto-Refactor)"
                                } else {
                                    "Automated Code Refactoring & Architectural Patch Studio"
                                },
                                color = VoidemPrimaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                            VoidemBadge(
                                text = "${state.codeRefactorPatches.count { it.isAppliedToWorkspace }}/${state.codeRefactorPatches.size} APPLIED",
                                color = VoidemNeonCyan
                            )
                        }

                        Button(
                            onClick = { viewModel.runLiveForgeAutoRefactor() },
                            enabled = !liveForgeState.isRefactorLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("run_live_refactor_gemini4_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemPrimaryAccent,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            if (liveForgeState.isRefactorLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = VoidemOnAccent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = if (liveForgeState.isRefactorLoading) {
                                    if (isPersian) "در حال تولید بازآرایی زنده با Gemini 4..." else "Generating Live Gemini 4 Refactor..."
                                } else {
                                    if (isPersian) {
                                        "بازآرایی و بهینه‌سازی زنده با Gemini 4 (Diff خودکار)"
                                    } else {
                                        "Generate Live Auto-Refactor with Gemini 4 (Auto-Diff)"
                                    }
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        liveForgeState.refactorError?.let { refErr ->
                            LiveErrorStrip(
                                message = refErr,
                                testTag = "forge_refactor_error_banner",
                                onRetry = { viewModel.runLiveForgeAutoRefactor() },
                                retryLabel = if (isPersian) "تلاش مجدد" else "Retry",
                                retryTestTag = "forge_refactor_retry_button"
                            )
                        }

                        state.codeRefactorPatches.forEachIndexed { idx, patch ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                color = VoidemSurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (patch.isAppliedToWorkspace) VoidemSuccess else VoidemBorderSubtle
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isPersian) patch.titleFa else patch.titleEn,
                                            color = VoidemPrimaryText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AppFontFamily,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "-${patch.complexityReductionPercent}% COMPLEXITY",
                                            color = VoidemSuccess,
                                            fontSize = 8.sp,
                                            fontFamily = MonoFontFamily
                                        )
                                    }
                                    Text(
                                        text = if (isPersian) patch.rationaleFa else patch.rationaleEn,
                                        color = VoidemSecondaryText,
                                        fontSize = 9.sp,
                                        fontFamily = AppFontFamily
                                    )
                                    Button(
                                        onClick = { viewModel.applyAutomatedRefactorPatch(patch.id) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag(if (idx == 0) "apply_refactor_patch_button" else "apply_refactor_patch_${patch.id}"),
                                        shape = RoundedCornerShape(6.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (patch.isAppliedToWorkspace) VoidemSuccess else VoidemPrimaryAccent,
                                            contentColor = if (patch.isAppliedToWorkspace) Color.Black else Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (patch.isAppliedToWorkspace) {
                                                if (isPersian) "✓ اعمال‌شده (نمایش در Diff Viewer)" else "✓ Applied (Shown in Live Diff)"
                                            } else {
                                                if (isPersian) "اعمال پچ و مقایسه در Diff Viewer" else "Apply Patch & Inspect Diff"
                                            },
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = AppFontFamily
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle)

                // Smart Semantic Prompt Compressor & Token Optimizer
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("semantic_prompt_compressor_panel"),
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val comp = state.promptCompressionReport
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPersian) {
                                        "فشرده‌ساز معنایی پرامپت و بهینه‌ساز مصرف توکن (حفظ ۱۰۰٪ کد و قیود)"
                                    } else {
                                        "Smart Semantic Prompt Compressor (100% Locked & Code Preserved)"
                                    },
                                    color = VoidemNeonCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = if (isPersian) comp.summaryFa else comp.summaryEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                            VoidemBadge(
                                text = "-${comp.tokenSavingsPercent}% TOKENS",
                                color = VoidemSuccess
                            )
                        }

                        Text(
                            text = "Tokens: ${comp.originalTokensCount} ➔ ${comp.compressedTokensCount} • Locked Invariants Intact: ${comp.lockedConstraintsPreservedCount} • Code Blocks: ${comp.codeBlocksPreservedCount}",
                            color = VoidemPrimaryText,
                            fontSize = 9.sp,
                            fontFamily = MonoFontFamily
                        )

                        Button(
                            onClick = { viewModel.compressActivePromptWithLiveGemini4() },
                            enabled = !liveForgeState.isCompressionLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("compress_active_prompt_tokens_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemNeonCyan,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            if (liveForgeState.isCompressionLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = VoidemOnAccent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = if (liveForgeState.isCompressionLoading) {
                                    if (isPersian) "در حال فشرده‌سازی معنایی زنده با Gemini 4..." else "Compressing Semantically with Live Gemini 4..."
                                } else {
                                    if (isPersian) {
                                        "فشرده‌سازی معنایی زنده با Gemini 4 (حفظ ۱۰۰٪ قیود و کد)"
                                    } else {
                                        "Live Gemini 4 Semantic Compressor (Preserve Rules & Code)"
                                    }
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }

                        liveForgeState.compressionError?.let { compErr ->
                            LiveErrorStrip(
                                message = compErr,
                                testTag = "forge_compression_error_banner",
                                onRetry = { viewModel.compressActivePromptWithLiveGemini4() },
                                retryLabel = if (isPersian) "تلاش مجدد" else "Retry",
                                retryTestTag = "forge_compression_retry_button"
                            )
                        }
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle)

                // Visual MCP JSON Schema Contract Designer & Validator
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mcp_json_schema_studio_panel"),
                    shape = RoundedCornerShape(10.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemSuccess.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val schemaRes = state.mcpSchemaValidationResult
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPersian) {
                                        "استودیو طراحی و اعتبارسنجی قراردادهای JSON Schema برای MCP"
                                    } else {
                                        "Visual MCP JSON Schema Contract Designer & Live Validator"
                                    },
                                    color = VoidemSuccess,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = AppFontFamily
                                )
                                Text(
                                    text = if (isPersian) schemaRes.summaryFa else schemaRes.summaryEn,
                                    color = VoidemSecondaryText,
                                    fontSize = 9.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                            VoidemBadge(
                                text = "${schemaRes.compliancePercent}% VALID",
                                color = if (schemaRes.isContractValid) VoidemSuccess else VoidemDanger
                            )
                        }

                        schemaRes.fieldChecks.forEach { chk ->
                            Text(
                                text = "${if (chk.passed) "✓" else "✗"} ${chk.fieldName}: expected=${chk.expectedType} | actual=${chk.actualType}",
                                color = if (chk.passed) VoidemSuccess else VoidemDanger,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                        }

                        Button(
                            onClick = { viewModel.validateMcpJsonSchemaContract() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("validate_mcp_json_schema_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidemSuccess,
                                contentColor = VoidemOnAccent
                            )
                        ) {
                            Text(
                                text = if (isPersian) {
                                    "اعتبارسنجی زنده قرارداد JSON Schema (Draft 2020-12) روی پیلود MCP"
                                } else {
                                    "Validate Live MCP Tool Payload Against JSON Schema 2020-12"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }
            }
        }
    }
}
