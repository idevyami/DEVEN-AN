package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.ObsidianVaultNote
import com.example.models.VaultEnrichmentUiState
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurfaceElevated

/**
 * Wave 19 Vault AI Summarization & Smart Knowledge-Graph WikiLink suggestion card.
 * Suggests links strictly matching real existing Vault notes and requires explicit user confirmation.
 */
@Composable
fun Wave19VaultEnrichmentCard(
    note: ObsidianVaultNote,
    enrichmentState: VaultEnrichmentUiState,
    isPersian: Boolean,
    onGenerate: () -> Unit,
    onToggleWikiLink: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActiveForNote = enrichmentState.activeNoteId == note.id
    val enrichment = enrichmentState.enrichment?.takeIf { it.noteId == note.id }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("wave19_vault_enrichment_card"),
        shape = RoundedCornerShape(14.dp),
        color = VoidemSurfaceElevated,
        border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onGenerate,
                enabled = !(isActiveForNote && enrichmentState.isGenerating),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("vault_ai_summarize_link_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, VoidemPrimaryAccent.copy(alpha = 0.65f))
            ) {
                if (isActiveForNote && enrichmentState.isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VoidemPrimaryAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isPersian) "در حال خلاصه‌سازی و تحلیل پیوندها..." else "Summarizing & discovering links...",
                        fontSize = 11.5.sp,
                        fontFamily = AppFontFamily
                    )
                } else {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = VoidemPrimaryAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "خلاصه‌سازی و پیوند هوشمند (Gemini 4)" else "Summarize & Smart-Link (Gemini 4)",
                        color = VoidemPrimaryAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }
            }

            if (isActiveForNote && !enrichmentState.errorMessage.isNullOrBlank()) {
                Text(
                    text = enrichmentState.errorMessage,
                    color = VoidemDanger,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = AppFontFamily
                )
            }

            if (enrichment != null) {
                Text(
                    text = "${enrichment.modelUsed} • ${enrichment.latencyMs}ms",
                    color = VoidemSuccess,
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp
                )
                Text(
                    text = enrichment.summary,
                    color = VoidemPrimaryText,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = AppFontFamily
                )
                if (enrichment.keyTakeaways.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        enrichment.keyTakeaways.forEach { bullet ->
                            Text(
                                text = "• $bullet",
                                color = VoidemSecondaryText,
                                fontSize = 11.sp,
                                fontFamily = AppFontFamily
                            )
                        }
                    }
                }

                if (enrichment.suggestedWikiLinks.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.Link, contentDescription = null, tint = VoidemNeonCyan, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (isPersian) "پیوندهای پیشنهادی به یادداشت‌های واقعی:" else "Suggested links to existing notes:",
                            color = VoidemNeonCyan,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        enrichment.suggestedWikiLinks.forEach { link ->
                            val selected = link in enrichmentState.selectedWikiLinks
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleWikiLink(link) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_suggested_link_${link.hashCode()}"),
                                label = { Text(link, fontSize = 11.sp, fontFamily = MonoFontFamily) }
                            )
                        }
                    }
                }

                if (enrichment.suggestedTags.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        enrichment.suggestedTags.forEach { tag ->
                            val selected = tag in enrichmentState.selectedTags
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleTag(tag) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_suggested_tag_${tag.hashCode()}"),
                                label = { Text(tag, fontSize = 11.sp, fontFamily = MonoFontFamily) }
                            )
                        }
                    }
                }

                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(containerColor = VoidemSuccess),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("vault_apply_enrichment_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "اعمال خلاصه و پیوندها روی یادداشت" else "Apply Summary & Links to Note",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
