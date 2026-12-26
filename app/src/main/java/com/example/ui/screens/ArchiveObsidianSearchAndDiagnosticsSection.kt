package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.MainUiState
import com.example.ui.components.VoidemBadge
import com.example.ui.components.VoidemPanel
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemMutedText
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryAccent
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.viewmodel.MainViewModel

internal fun LazyListScope.archiveObsidianSearchAndDiagnosticsItems(
    state: MainUiState,
    viewModel: MainViewModel,
    isPersian: Boolean,
    clipboard: ClipboardManager
) {
    // SQLite FTS4 Full-Text Search
    item {
        var ftsQueryInput by remember(state.ftsSearchQuery) { mutableStateOf(state.ftsSearchQuery) }
        val categories = listOf("ALL", "OBSIDIAN", "MEMORY", "PROMPT", "TASK")
        VoidemPanel(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sqlite_fts4_search_panel"),
            accentColor = VoidemNeonCyan
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPersian) {
                            "جستجوی تمام‌متن SQLite FTS4 (یادداشت‌ها، حافظه، پرامپت‌ها و تسک‌ها)"
                        } else {
                            "SQLite FTS4 Full-Text Search (Vault, Memory, Prompts & Tasks)"
                        },
                        color = VoidemPrimaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${state.ftsSearchResults.size} HITS",
                        color = VoidemNeonCyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories, key = { it }) { cat ->
                        val selected = state.ftsSearchCategory == cat
                        val catLabel = if (isPersian) {
                            when (cat) {
                                "ALL" -> "همه"
                                "OBSIDIAN" -> "یادداشت‌ها"
                                "MEMORY" -> "حافظه"
                                "PROMPT" -> "پرامپت‌ها"
                                "PROJECT" -> "پروژه‌ها"
                                else -> cat
                            }
                        } else {
                            cat
                        }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.searchVaultFts(ftsQueryInput, cat)
                                }
                                .testTag("fts_filter_$cat"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) VoidemNeonCyan.copy(alpha = 0.2f) else VoidemSurfaceElevated,
                            border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, if (selected) VoidemNeonCyan else VoidemBorderSubtle)
                        ) {
                            Text(
                                text = catLabel,
                                color = if (selected) VoidemNeonCyan else VoidemSecondaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFontFamily,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = ftsQueryInput,
                        onValueChange = {
                            ftsQueryInput = it
                            viewModel.searchVaultFts(it, state.ftsSearchCategory)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fts_search_input"),
                        placeholder = {
                            Text(
                                text = if (isPersian) "جستجو در یادداشت‌ها، حافظه و پروژه‌ها..." else "Search FTS4 index (e.g., MCP, Council, SQLite)...",
                                fontSize = 11.sp,
                                color = VoidemMutedText,
                                fontFamily = AppFontFamily
                            )
                        },
                        singleLine = true
                    )
                    Button(
                        onClick = { viewModel.searchVaultFts(ftsQueryInput, state.ftsSearchCategory) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fts_search_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemNeonCyan,
                            contentColor = VoidemOnAccent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (isPersian) "جستجو" else "FTS Query",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                if (ftsQueryInput.isNotBlank() || state.ftsSearchCategory != "ALL") {
                    Spacer(modifier = Modifier.height(8.dp))
                    state.ftsSearchResults.take(4).forEach { hit ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (hit.category == "OBSIDIAN") {
                                        viewModel.selectObsidianNote(hit.docId)
                                    } else {
                                        clipboard.setText(AnnotatedString("${hit.title}\n${hit.snippet}"))
                                        viewModel.notifyBanner(
                                            if (isPersian) "نتیجه جستجو کپی شد: ${hit.title}" else "Copied FTS4 hit: ${hit.title}"
                                        )
                                    }
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = VoidemSurfaceElevated,
                            border = if (state.isDarkTheme) null else BorderStroke(0.5.dp, VoidemNeonCyan.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = hit.title,
                                        color = VoidemPrimaryText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${hit.category} • ${hit.rankBadge}",
                                        color = VoidemNeonCyan,
                                        fontSize = 8.sp,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = hit.snippet,
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Hybrid Semantic Search (TF-IDF Cosine + FTS4) & Graph Clustering
    item {
        var semanticQueryText by remember(state.semanticSearchQuery) { mutableStateOf(state.semanticSearchQuery) }
        VoidemPanel(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hybrid_semantic_clustering_panel"),
            accentColor = VoidemSecondaryAccent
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
                                "موتور جستجوی معنایی هیبریدی و خوشه‌بندی هوشمند گراف دانش"
                            } else {
                                "Hybrid Semantic Search (Cosine TF-IDF + FTS4) & Graph Clustering"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isPersian) {
                                "ترکیب امتیاز واژگانی SQLite FTS4 با شباهت کسینوسی برداری و کشف خودکار خوشه‌های موضوعی"
                            } else {
                                "Fuses SQLite FTS4 lexical ranking with TF-IDF cosine vector similarity & community clustering"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 10.sp
                        )
                    }
                    VoidemBadge(
                        text = "${state.semanticKnowledgeClusters.size} CLUSTERS",
                        color = VoidemNeonCyan
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = semanticQueryText,
                        onValueChange = { semanticQueryText = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("semantic_search_query_input"),
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = if (isPersian) "جستجوی مفهومی و معنایی..." else "Conceptual semantic query...",
                                color = VoidemMutedText,
                                fontSize = 10.sp
                            )
                        }
                    )
                    Button(
                        onClick = { viewModel.runHybridSemanticSearchAndClustering(semanticQueryText) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("run_semantic_cluster_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemSecondaryAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = if (isPersian) "کاوش معنایی و خوشه‌بندی" else "Semantic Cluster",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                state.semanticKnowledgeClusters.forEach { cluster ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPersian) cluster.clusterTitleFa else cluster.clusterTitleEn,
                                    color = VoidemPrimaryText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${cluster.dominantThemeBadge} • Cohesion ${cluster.cohesionScorePercent}%",
                                    color = VoidemNeonCyan,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily
                                )
                            }
                            Text(
                                text = if (isPersian) cluster.summaryFa else cluster.summaryEn,
                                color = VoidemSecondaryText,
                                fontSize = 9.sp
                            )
                            Text(
                                text = "Notes: ${cluster.memberNoteTitles.joinToString(" • ")} (${cluster.bridgeWikiLinksCount} [[WikiLinks]])",
                                color = VoidemSuccess,
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            )
                        }
                    }
                }

                state.hybridSemanticHits.take(3).forEach { sHit ->
                    Text(
                        text = "◈ [Fused ${sHit.hybridFusedScore}% = FTS ${sHit.lexicalFtsScore}% + Cosine ${sHit.semanticCosinePercent}%] ${sHit.title} (${sHit.clusterName})",
                        color = VoidemNeonCyan,
                        fontSize = 9.sp,
                        fontFamily = MonoFontFamily
                    )
                }
            }
        }
    }

    // Live SQLite Database Studio, Schema Inspector & CSV/JSON Exporter
    item {
        val studio = state.sqliteStudioSnapshot
        VoidemPanel(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sqlite_database_studio_panel"),
            accentColor = VoidemSuccess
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
                                "استودیو زنده دیتابیس SQLite، بازرس جداول و خروجی CSV/JSON"
                            } else {
                                "Live SQLite Database Studio, Schema Inspector & CSV/JSON Exporter"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${studio.dbFileName} • ${studio.journalMode} • PageSize=${studio.pageSizeBytes}B",
                            color = VoidemNeonCyan,
                            fontSize = 9.sp,
                            fontFamily = MonoFontFamily
                        )
                    }
                    VoidemBadge(
                        text = "${studio.totalIndexedRows} ROWS",
                        color = VoidemSuccess
                    )
                }

                studio.tables.forEach { tbl ->
                    Text(
                        text = "▦ ${tbl.tableName} [${tbl.tableType}] (${tbl.rowCount} rows) -> (${tbl.columnsList.joinToString(", ")})",
                        color = VoidemSecondaryText,
                        fontSize = 9.sp,
                        fontFamily = MonoFontFamily
                    )
                }

                Button(
                    onClick = { viewModel.runSqliteDatabaseStudioAndExport() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("export_sqlite_csv_json_button"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemSuccess,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Text(
                        text = if (isPersian) {
                            "بازرسی زنده جداول SQLite و ذخیره فایل‌های CSV و JSON روی دیسک"
                        } else {
                            "Inspect Live SQLite Tables & Export CSV + JSON Dumps to Disk"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (studio.exportedBytesTotal > 0L) {
                    Text(
                        text = "CSV: ${studio.exportedCsvPath.substringAfterLast("/")} | JSON: ${studio.exportedJsonPath.substringAfterLast("/")} (${studio.exportedBytesTotal} B)",
                        color = VoidemSuccess,
                        fontSize = 9.sp,
                        fontFamily = MonoFontFamily
                    )
                }
            }
        }
    }

    // Smart Memory Deduplicator & SQLite VACUUM / WAL Optimizer
    item {
        val compaction = state.storageCompactionReport
        VoidemPanel(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("storage_compaction_vacuum_panel"),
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
                                "🧹 موتور پاک‌سازی هوشمند، حذف داده‌های تکراری و SQLite VACUUM"
                            } else {
                                "🧹 Smart Memory Deduplicator & SQLite VACUUM / WAL Optimizer"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isPersian) compaction.summaryFa else compaction.summaryEn,
                            color = VoidemSecondaryText,
                            fontSize = 9.sp
                        )
                    }
                    VoidemBadge(
                        text = if (compaction.sqliteVacuumExecuted) "VACUUM OK" else "READY",
                        color = VoidemNeonCyan
                    )
                }

                Text(
                    text = "WAL: ${compaction.walCheckpointStatus} • Freed: ${compaction.bytesReclaimed / 1024} KB • Deduped Notes: ${compaction.duplicateNotesRemoved} • Deduped Tasks: ${compaction.duplicateTasksRemoved}",
                    color = VoidemSecondaryText,
                    fontSize = 9.sp,
                    fontFamily = MonoFontFamily
                )

                Button(
                    onClick = { viewModel.runMasterSystemHarmonizeAndVacuum() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("run_storage_vacuum_button"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemNeonCyan,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Text(
                        text = if (isPersian) {
                            "اجرای SQLite VACUUM + WAL Checkpoint و ادغام یادداشت‌ها/تسک‌های تکراری"
                        } else {
                            "Execute SQLite VACUUM + WAL Checkpoint & Merge Duplicate Notes/Tasks"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }

    // Workspace SHA-256 Integrity Manifest & Orphan WikiLink Auto-Resolver
    item {
        val manifest = state.workspaceIntegrityManifest
        VoidemPanel(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("workspace_sha256_integrity_panel"),
            accentColor = VoidemSuccess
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
                                "🔐 مانیفست یکپارچگی SHA-256 و ترمیم‌گر خودکار پیوندهای یتیم [[WikiLink]]"
                            } else {
                                "🔐 Workspace SHA-256 Integrity Manifest & Orphan [[WikiLink]] Auto-Resolver"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isPersian) manifest.summaryFa else manifest.summaryEn,
                            color = VoidemSecondaryText,
                            fontSize = 9.sp
                        )
                    }
                    VoidemBadge(
                        text = "SHA-256 OK",
                        color = VoidemSuccess
                    )
                }

                Text(
                    text = "Digest: ${manifest.sha256DigestHex.take(32)}… • Entities: ${manifest.totalTrackedEntities} • Auto-Resolved Orphans: ${manifest.orphanWikiLinksAutoResolvedCount}",
                    color = VoidemNeonCyan,
                    fontSize = 9.sp,
                    fontFamily = MonoFontFamily
                )

                Button(
                    onClick = { viewModel.runWorkspaceSha256IntegrityAndOrphanResolver(true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("resolve_orphan_wikilinks_button"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemSuccess,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Text(
                        text = if (isPersian) {
                            "محاسبه هش SHA-256 کل سیستم و ساخت خودکار یادداشت برای پیوندهای [[WikiLink]] یتیم"
                        } else {
                            "Verify Workspace SHA-256 Digest & Auto-Resolve Orphan [[WikiLinks]]"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}
