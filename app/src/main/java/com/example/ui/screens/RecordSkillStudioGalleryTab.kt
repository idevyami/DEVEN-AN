package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSharedSkill
import com.example.skills.RecordedSkill
import com.example.skills.SkillCategory
import com.example.skills.SkillTemplatePreset
import com.example.ui.components.VoidemBadge
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBackground
import com.example.ui.theme.VoidemBorderSubtle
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplatesAndCloudGalleryTabSection(
    isPersian: Boolean,
    isSignedIn: Boolean,
    recordedSkills: List<RecordedSkill>,
    templatePresets: List<SkillTemplatePreset>,
    cloudSharedSkills: List<CloudSharedSkill>,
    onInstallTemplate: (presetId: String) -> Unit,
    onInstallCloudShared: (CloudSharedSkill) -> Unit,
    onPublishSkillToCloudGallery: (skillId: String) -> Unit
) {
    var showCloudTab by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSkillToPublish by remember(recordedSkills) {
        mutableStateOf(recordedSkills.firstOrNull()?.id.orEmpty())
    }
    var previewMarkdownId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("templates_and_cloud_gallery_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Switcher: Ready Templates vs Cloud Shared Gallery
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = VoidemSurface,
            border = if (com.example.ui.theme.L.isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VoidemBadge(
                        text = if (isPersian) "گالری قالب‌ها" else "Templates",
                        color = VoidemPrimaryAccent
                    )
                    VoidemBadge(
                        text = if (isSignedIn) {
                            if (isPersian) "متصل به ابر" else "Cloud Synced"
                        } else {
                            if (isPersian) "قالب‌های آفلاین" else "Offline Presets"
                        },
                        color = if (isSignedIn) VoidemSuccess else VoidemWarning
                    )
                }

                Text(
                    text = if (isPersian) "گالری قالب‌های آماده و اشتراک ابری" else "Skill Templates & Cloud Gallery",
                    color = VoidemPrimaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFontFamily
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GalleryModeButton(
                        label = if (isPersian) "قالب‌های آماده (${templatePresets.size})" else "Ready Templates (${templatePresets.size})",
                        selected = !showCloudTab,
                        accent = VoidemPrimaryAccent,
                        testTag = "gallery_mode_templates_button",
                        modifier = Modifier.weight(1f),
                        onClick = { showCloudTab = false }
                    )
                    GalleryModeButton(
                        label = if (isPersian) "گالری ابری (${cloudSharedSkills.size})" else "Cloud Shared (${cloudSharedSkills.size})",
                        selected = showCloudTab,
                        accent = VoidemNeonCyan,
                        testTag = "gallery_mode_cloud_button",
                        modifier = Modifier.weight(1f),
                        onClick = { showCloudTab = true }
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(if (isPersian) "جستجو در قالب‌ها و مهارت‌های اشتراکی..." else "Search templates & shared skills...", fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gallery_search_input"),
                    singleLine = true,
                    colors = skillStudioFieldColors()
                )
            }
        }

        val q = remember(searchQuery) { searchQuery.trim().lowercase() }
        val installedSlugs = remember(recordedSkills) { recordedSkills.mapTo(HashSet()) { it.slug } }

        if (!showCloudTab) {
            val filteredPresets = remember(templatePresets, q) {
                templatePresets.filter { preset ->
                    q.isBlank() ||
                        preset.skill.titleFa.lowercase().contains(q) ||
                        preset.skill.titleEn.lowercase().contains(q) ||
                        preset.highlightBadge.lowercase().contains(q)
                }
            }
            filteredPresets.forEach { preset ->
                val alreadyInstalled = preset.skill.slug in installedSlugs
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("template_preset_${preset.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = VoidemSurface,
                    border = BorderStroke(
                        1.dp,
                        if (preset.isVisionReady) VoidemNeonCyan.copy(alpha = 0.55f) else VoidemBorderSubtle
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VoidemBadge(text = preset.highlightBadge, color = VoidemNeonCyan)
                            VoidemBadge(text = "${preset.skill.steps.size} ${if (isPersian) "گام" else "STEPS"}", color = VoidemPrimaryAccent)
                            if (alreadyInstalled) {
                                VoidemBadge(text = if (isPersian) "نصب‌شده ✓" else "INSTALLED ✓", color = VoidemSuccess)
                            }
                        }
                        Text(
                            text = if (isPersian) preset.skill.titleFa else preset.skill.titleEn,
                            color = VoidemPrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) preset.skill.descriptionFa else preset.skill.descriptionEn,
                            color = VoidemSecondaryText,
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onInstallTemplate(preset.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("install_template_${preset.id}"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (alreadyInstalled) VoidemSurfaceElevated else VoidemPrimaryAccent,
                                    contentColor = if (alreadyInstalled) VoidemSuccess else Color.Black
                                )
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (alreadyInstalled) {
                                        if (isPersian) "نصب مجدد در کتابخانه" else "Re-Check in Library"
                                    } else {
                                        if (isPersian) "نصب فوری در کتابخانه" else "1-Tap Install Skill"
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    previewMarkdownId = if (previewMarkdownId == preset.id) null else preset.id
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, VoidemBorderSubtle)
                            ) {
                                Text("SKILL.md", color = VoidemNeonCyan, fontSize = 11.sp, fontFamily = MonoFontFamily)
                            }
                        }

                        if (previewMarkdownId == preset.id) {
                            SkillMarkdownPreviewBox(
                                markdown = preset.skill.compiledSkillMarkdown,
                                isPersian = isPersian
                            )
                        }
                    }
                }
            }
        } else {
            // Publish Local Skill to Firestore Shared Gallery Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = VoidemSurface,
                border = BorderStroke(1.dp, VoidemSecondaryAccent.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isPersian) "انتشار مهارت شما در گالری ابری Firestore" else "Publish Your Skill to Cloud Shared Gallery",
                        color = VoidemSecondaryAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = AppFontFamily
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        recordedSkills.forEach { s ->
                            val picked = selectedSkillToPublish == s.id
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { selectedSkillToPublish = s.id },
                                shape = RoundedCornerShape(9.dp),
                                color = if (picked) VoidemSecondaryAccent.copy(alpha = 0.22f) else VoidemBackground,
                                border = BorderStroke(1.dp, if (picked) VoidemSecondaryAccent else VoidemBorderSubtle)
                            ) {
                                Text(
                                    text = if (isPersian) s.titleFa.take(28) else s.titleEn.take(28),
                                    color = if (picked) VoidemSecondaryAccent else VoidemPrimaryText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            if (selectedSkillToPublish.isNotBlank()) {
                                onPublishSkillToCloudGallery(selectedSkillToPublish)
                            }
                        },
                        enabled = selectedSkillToPublish.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("publish_skill_to_cloud_gallery_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemSecondaryAccent,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) "انتشار عمومی در گالری ابری" else "Publish to Cloud Gallery",
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }

            if (!isSignedIn) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (isPersian) {
                            "برای مشاهده و نصب مهارت‌های اشتراکی ابر ابتدا در بخش Cloud Sync با حساب گوگل وارد شوید."
                        } else {
                            "Sign in with Google in Cloud Sync to browse & install community shared skills from Firestore."
                        },
                        color = VoidemWarning,
                        fontSize = 12.sp,
                        fontFamily = AppFontFamily,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                val filteredCloud = remember(cloudSharedSkills, q) {
                    cloudSharedSkills.filter { shared ->
                        q.isBlank() ||
                            shared.titleFa.lowercase().contains(q) ||
                            shared.titleEn.lowercase().contains(q) ||
                            shared.slug.lowercase().contains(q) ||
                            shared.authorName.lowercase().contains(q)
                    }
                }
                if (filteredCloud.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = VoidemSurface,
                        border = BorderStroke(1.dp, VoidemBorderSubtle)
                    ) {
                        Text(
                            text = if (isPersian) {
                                "هنوز مهارتی در گالری ابری منتشر نشده است. اولین مهارت خود را از بالا منتشر کنید!"
                            } else {
                                "No shared skills published yet. Be the first to publish one above!"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    filteredCloud.forEach { shared ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = VoidemSurface,
                            border = BorderStroke(1.dp, VoidemNeonCyan.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VoidemBadge(text = shared.category, color = VoidemNeonCyan)
                                    VoidemBadge(text = "${shared.stepsCount} STEPS", color = VoidemPrimaryAccent)
                                    VoidemBadge(text = "${shared.installsCount} INSTALLS", color = VoidemSuccess)
                                }
                                Text(
                                    text = if (isPersian) shared.titleFa else shared.titleEn,
                                    color = VoidemPrimaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${if (isPersian) "نویسنده:" else "By"} ${shared.authorName} • ${if (isPersian) shared.descriptionFa else shared.descriptionEn}",
                                    color = VoidemSecondaryText,
                                    fontSize = 11.sp
                                )
                                Button(
                                    onClick = { onInstallCloudShared(shared) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VoidemNeonCyan,
                                        contentColor = VoidemOnAccent
                                    )
                                ) {
                                    Icon(Icons.Default.Cloud, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isPersian) "نصب از گالری ابری" else "Install Shared Skill",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryModeButton(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent else VoidemSurfaceElevated,
        border = BorderStroke(1.dp, if (selected) accent else VoidemBorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = if (selected) Color.Black else VoidemPrimaryText,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = AppFontFamily,
                maxLines = 1
            )
        }
    }
}
