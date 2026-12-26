package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.automation.TeachModeAppSignature
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun TeachModeConfirmOnDeviceDialog(
    signature: TeachModeAppSignature,
    isPersian: Boolean,
    onConfirmCalibrated: (TeachModeAppSignature) -> Unit,
    onDismiss: () -> Unit
) {
    var checkAppOpened by remember { mutableStateOf(false) }
    var checkInputVerified by remember { mutableStateOf(false) }
    var checkSendAndResponseVerified by remember { mutableStateOf(false) }
    val allChecked = checkAppOpened && checkInputVerified && checkSendAndResponseVerified

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .testTag("teach_confirm_on_device_dialog"),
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
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = if (isPersian) "تأیید روی دستگاه" else "Confirm on device",
                            tint = VoidemSuccess,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isPersian) {
                                "تأیید روی دستگاه (${signature.appName})"
                            } else {
                                "Confirm On Device (${signature.appName})"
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
                            .testTag("teach_confirm_on_device_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isPersian) "بستن" else "Close",
                            tint = VoidemSecondaryText
                        )
                    }
                }

                Text(
                    text = if (isPersian) {
                        "پیش از علامت‌گذاری به‌عنوان کالیبره‌شده، موارد زیر را روی همین دستگاه تأیید کنید:"
                    } else {
                        "Verify each item on this physical device before marking these selectors calibrated:"
                    },
                    color = VoidemSecondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = AppFontFamily
                )

                Text(
                    text = "pkg: ${signature.packageName}",
                    color = VoidemPrimaryText,
                    fontSize = 10.5.sp,
                    fontFamily = MonoFontFamily
                )

                ConfirmChecklistItem(
                    checked = checkAppOpened,
                    onToggle = { checkAppOpened = !checkAppOpened },
                    label = if (isPersian) {
                        "برنامه با بسته صحیح روی این دستگاه نصب و باز می‌شود"
                    } else {
                        "Target app opens cleanly with matching package ID"
                    },
                    tag = "teach_confirm_check_1"
                )
                ConfirmChecklistItem(
                    checked = checkInputVerified,
                    onToggle = { checkInputVerified = !checkInputVerified },
                    label = if (isPersian) {
                        "فیلد ورودی پرامپت شناسایی شد و متن را می‌پذیرد"
                    } else {
                        "Prompt input selector located and accepts text"
                    },
                    tag = "teach_confirm_check_2"
                )
                ConfirmChecklistItem(
                    checked = checkSendAndResponseVerified,
                    onToggle = { checkSendAndResponseVerified = !checkSendAndResponseVerified },
                    label = if (isPersian) {
                        "دکمه ارسال و استخراج پاسخ روی این دستگاه بررسی شد"
                    } else {
                        "Send button and response extraction verified"
                    },
                    tag = "teach_confirm_check_3"
                )

                Button(
                    onClick = {
                        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        onConfirmCalibrated(
                            signature.copy(
                                confidencePercent = 96,
                                isUserCalibrated = true,
                                lastVerifiedTimestamp = "Verified On Device ($today)"
                            )
                        )
                    },
                    enabled = allChecked,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("teach_confirm_on_device_submit_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidemSuccess,
                        contentColor = VoidemOnAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPersian) "تأیید و کالیبره‌شدن (۹۶٪)" else "Mark Calibrated (96%)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfirmChecklistItem(
    checked: Boolean,
    onToggle: () -> Unit,
    label: String,
    tag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggle() }
            .testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = if (checked) VoidemSuccess.copy(alpha = 0.12f) else VoidemSurfaceElevated,
        border = BorderStroke(1.dp, if (checked) VoidemSuccess.copy(alpha = 0.6f) else VoidemBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = VoidemSuccess,
                    checkmarkColor = VoidemOnAccent
                )
            )
            Text(
                text = label,
                color = VoidemPrimaryText,
                fontSize = 11.5.sp,
                fontFamily = AppFontFamily,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            )
        }
    }
}
