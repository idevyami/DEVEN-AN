package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.automation.TeachModeAppSignature
import com.example.automation.TeachModeRegistry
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
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

@Composable
internal fun TeachModeImportJsonDialog(
    selectedAppId: String,
    selectedAppName: String,
    isPersian: Boolean,
    onImportValidatedSignature: (TeachModeAppSignature) -> Unit,
    onDismiss: () -> Unit,
    selectedPackageName: String = ""
) {
    var rawJson by remember { mutableStateOf("") }
    var parseResult by remember { mutableStateOf<Result<TeachModeAppSignature>?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .testTag("teach_import_json_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = VoidemSurface,
            border = BorderStroke(1.dp, VoidemBorderSubtle)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileUpload,
                            contentDescription = if (isPersian) "ورود JSON" else "Import JSON",
                            tint = VoidemNeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isPersian) {
                                "ورود JSON برای $selectedAppName"
                            } else {
                                "Import Selector JSON ($selectedAppName)"
                            },
                            color = VoidemPrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("teach_import_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isPersian) "بستن" else "Close",
                            tint = VoidemSecondaryText
                        )
                    }
                }

                OutlinedTextField(
                    value = rawJson,
                    onValueChange = {
                        rawJson = it
                        parseResult = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .testTag("teach_import_json_input"),
                    placeholder = {
                        Text(
                            text = if (isPersian) {
                                "JSON خروجی‌شده از TeachModeRegistry را اینجا بچسبانید..."
                            } else {
                                "Paste TeachModeRegistry exported JSON here..."
                            },
                            fontSize = 11.sp
                        )
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = VoidemPrimaryText
                    ),
                    maxLines = 8
                )

                OutlinedButton(
                    onClick = {
                        parseResult = TeachModeRegistry.parseAndValidateSignatureJson(
                            rawJson = rawJson,
                            expectedAppId = selectedAppId,
                            expectedPackageName = selectedPackageName.takeIf { it.isNotBlank() }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("teach_import_validate_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VoidemNeonCyan)
                ) {
                    Text(
                        text = if (isPersian) "اعتبارسنجی و پیش‌نمایش" else "Validate & Preview",
                        color = VoidemNeonCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily
                    )
                }

                parseResult?.onFailure { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = VoidemDanger.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, VoidemDanger.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teach_import_error_card")
                    ) {
                        Text(
                            text = err.message ?: "Invalid JSON",
                            color = VoidemDanger,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                val validSignature = parseResult?.getOrNull()
                if (validSignature != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VoidemSurfaceElevated,
                        border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {}
                            .testTag("teach_import_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = if (isPersian) "تأییدنشده" else "Unverified",
                                    tint = VoidemWarning,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isPersian) {
                                        "وضعیت اعتماد: تأییدنشده (۴۵٪) — نیازمند تأیید روی این دستگاه"
                                    } else {
                                        "Trust: UNVERIFIED (45%) — confirm on this device before calibrating"
                                    },
                                    color = VoidemWarning,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.testTag("teach_import_package_match_row")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = if (isPersian) "تطابق نام بسته تأیید شد" else "Package name matched",
                                    tint = VoidemSuccess,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isPersian) {
                                        "بسته مطابق با برنامه انتخاب‌شده: ${validSignature.packageName}"
                                    } else {
                                        "Package matched: ${validSignature.packageName}"
                                    },
                                    color = VoidemSuccess,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "appId: ${validSignature.appId} • pkg: ${validSignature.packageName}",
                                color = VoidemPrimaryText,
                                fontSize = 10.5.sp,
                                fontFamily = MonoFontFamily
                            )
                            Text(
                                text = "input: ${validSignature.primaryInputSelector}",
                                color = VoidemSecondaryText,
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (validSignature.primarySendSelector.isNotBlank()) {
                                Text(
                                    text = "send: ${validSignature.primarySendSelector}",
                                    color = VoidemSecondaryText,
                                    fontSize = 10.sp,
                                    fontFamily = MonoFontFamily,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Button(
                        onClick = { onImportValidatedSignature(validSignature) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("teach_import_confirm_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemPrimaryAccent,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileUpload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) {
                                "ورود به‌عنوان برآورد تأییدنشده"
                            } else {
                                "Import as Unverified Estimate"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}
