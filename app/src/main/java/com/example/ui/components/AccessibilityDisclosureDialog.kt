package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemOnAccent
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated
import com.example.ui.theme.VoidemWarning

/**
 * Prominent bilingual disclosure & explicit consent dialog shown strictly before
 * directing the user to Android Accessibility Settings for WorkflowAccessibilityService.
 */
@Composable
fun AccessibilityDisclosureDialog(
    isPersian: Boolean,
    initiallyAccepted: Boolean = false,
    onAcceptAndContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    var consentChecked by remember(initiallyAccepted) { mutableStateOf(initiallyAccepted) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .testTag("accessibility_disclosure_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = VoidemSurface,
            border = BorderStroke(1.dp, VoidemWarning.copy(alpha = 0.55f)),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(VoidemWarning.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = if (isPersian) "اعلام شفاف دسترسی‌پذیری" else "Accessibility disclosure",
                            tint = VoidemWarning,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) "اعلام شفاف سرویس Accessibility" else "Accessibility Service Disclosure",
                            color = VoidemPrimaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) "رضایت آگاهانه پیش از باز کردن تنظیمات گوشی" else "Explicit consent before opening system settings",
                            color = VoidemSecondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }

                HorizontalDivider(color = VoidemBorderSubtle)

                Text(
                    text = if (isPersian) {
                        "برنامه DEVEN فقط زمانی از سرویس Accessibility اندروید (WorkflowAccessibilityService) استفاده می‌کند که خودتان مأموریت‌های خودکارسازی یا انتقال پرامپت میان اپلیکیشن‌ها را فعال کنید."
                    } else {
                        "DEVEN only uses Android's Accessibility API (WorkflowAccessibilityService) when you explicitly trigger cross-app prompt relaying or agent automation missions."
                    },
                    color = VoidemPrimaryText,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    fontFamily = AppFontFamily
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VoidemSurfaceElevated,
                    border = BorderStroke(0.5.dp, VoidemBorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DisclosureBullet(
                            text = if (isPersian) {
                                "اطلاعات قابل دسترس: فقط متن دکمه‌ها و فیلدهای ورودی صفحه‌ای که روی آن فرمان اجرا می‌کنید."
                            } else {
                                "What is accessed: Only visible UI labels and input fields of the screen you instruct DEVEN to act on."
                            }
                        )
                        DisclosureBullet(
                            text = if (isPersian) {
                                "حریم خصوصی: محتوای صفحه در پس‌زمینه جمع‌آوری، فروخته یا به صورت پنهانی آپلود نمی‌شود."
                            } else {
                                "Privacy: Screen content is never collected in the background, sold, or silently uploaded."
                            }
                        )
                        DisclosureBullet(
                            text = if (isPersian) {
                                "کنترل کامل: هر زمان بخواهید می‌توانید این سرویس را از تنظیمات دسترسی‌پذیری گوشی خاموش کنید."
                            } else {
                                "Full control: You can disable this service at any time in Android Accessibility Settings."
                            }
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { consentChecked = !consentChecked }
                        .testTag("accessibility_disclosure_consent_row"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (consentChecked) VoidemSuccess.copy(alpha = 0.12f) else VoidemSurfaceElevated,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (consentChecked) VoidemSuccess.copy(alpha = 0.6f) else VoidemBorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = consentChecked,
                            onCheckedChange = { consentChecked = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = VoidemSuccess,
                                checkmarkColor = VoidemOnAccent
                            ),
                            modifier = Modifier.testTag("accessibility_disclosure_checkbox")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPersian) {
                                "این توضیحات را مطالعه کردم و با باز کردن تنظیمات Accessibility موافقم."
                            } else {
                                "I understand how Accessibility is used and agree to open system settings."
                            },
                            color = VoidemPrimaryText,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("accessibility_disclosure_cancel_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (isPersian) "انصراف" else "Cancel",
                            color = VoidemSecondaryText,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFontFamily
                        )
                    }
                    Button(
                        onClick = onAcceptAndContinue,
                        enabled = consentChecked,
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("accessibility_disclosure_confirm_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidemPrimaryAccent,
                            contentColor = VoidemOnAccent
                        )
                    ) {
                        Text(
                            text = if (isPersian) "تأیید و باز کردن تنظیمات" else "Agree & Open Settings",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DisclosureBullet(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = VoidemSuccess,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Text(
            text = text,
            color = VoidemSecondaryText,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            fontFamily = AppFontFamily,
            modifier = Modifier.weight(1f)
        )
    }
}
