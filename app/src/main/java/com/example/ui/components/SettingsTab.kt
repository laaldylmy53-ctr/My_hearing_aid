package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.AudioEngineStatus
import com.example.data.local.AppSettings
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SafeGreen
import kotlin.math.roundToInt

@Composable
fun SettingsTabContent(
    settings: AppSettings,
    engineStatus: AudioEngineStatus,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSafeThresholdChange: (Int) -> Unit,
    onToggleAutoApply: (Boolean) -> Unit,
    onToggleHearingWarning: (Boolean) -> Unit,
    onRetryAttachEffects: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Preferences card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "تفضيلات التطبيق",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(Modifier.height(14.dp))

                SimpleSwitchRow(
                    icon = Icons.Rounded.DarkMode,
                    title = "الوضع الليلي",
                    subtitle = "مريح للعين ومناسب لأجواء الاستوديوهات",
                    checked = settings.isDarkTheme,
                    onCheckedChange = onToggleDarkTheme,
                    testTag = "settings_dark_mode_switch"
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                SimpleSwitchRow(
                    icon = Icons.Rounded.AutoMode,
                    title = "تطبيق تلقائي عند الاتصال",
                    subtitle = "استعادة إعدادات السماعة فور اتصالها بالبلوتوث",
                    checked = settings.autoApplyOnConnect,
                    onCheckedChange = onToggleAutoApply,
                    testTag = "settings_auto_apply_switch"
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                SimpleSwitchRow(
                    icon = Icons.Rounded.WarningAmber,
                    title = "تنبيه حماية السمع",
                    subtitle = "إظهار رسالة تأكيد عند تجاوز الحد الآمن للصوت",
                    checked = settings.hearingWarningEnabled,
                    onCheckedChange = onToggleHearingWarning,
                    testTag = "settings_warning_switch"
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الحد الآمن لمستوى الصوت",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${settings.safeVolumeThreshold}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.safeVolumeThreshold.toFloat(),
                    onValueChange = { onSafeThresholdChange(it.roundToInt()) },
                    valueRange = 50f..95f,
                    modifier = Modifier.testTag("settings_safe_threshold_slider")
                )
            }
        }

        // Engine Diagnostics Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "حالة محرك الصوت",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = engineStatus.statusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                StatusItem("معادل الصوت (${engineStatus.bandCount} نطاقات)", engineStatus.equalizerAttached)
                StatusItem("تعزيز الجهير (BassBoost)", engineStatus.bassBoostAttached)
                StatusItem("مضخم وضوح الصوت (Loudness)", engineStatus.loudnessAttached)
                StatusItem("محدد التشويه (DynamicsProcessing)", engineStatus.limiterAttached)

                OutlinedButton(
                    onClick = onRetryAttachEffects,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("retry_attach_effects_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("إعادة ربط محرك الصوت")
                }
            }
        }

        // Android Capabilities & Permissions Guide
        InfoGuideCard(
            icon = Icons.Rounded.Info,
            title = "ماذا يسمح به أندرويد وما القيود؟",
            bullets = listOf(
                "يسمح بالتحكم بمستوى صوت الوسائط، المعادل، تعزيز الجهير، ومحدد منع التشويه (Android 9+).",
                "يسمح بقراءة اسم السماعة المتصلة ونسبة بطاريتها إذا كانت السماعة ترسلها للنظام.",
                "لا يسمح للتطبيقات بتغيير موازنة اليمين واليسار لجميع تطبيقات الهاتف؛ لذا نوفر اختبار ستيريو ورابطاً لإعدادات سهولة الاستخدام.",
                "بعض الهواتف تمنع المعادل العام للتطبيقات التي تستخدم معالجة صوتية خاصة (مثل Dolby Atmos)."
            )
        )

        InfoGuideCard(
            icon = Icons.Rounded.Security,
            title = "الصلاحيات المطلوبة فقط",
            bullets = listOf(
                "BLUETOOTH_CONNECT (أندرويد 12+): لقراءة أسماء السماعات المقترنة وحالة اتصالها.",
                "MODIFY_AUDIO_SETTINGS: لربط مؤثرات الصوت والمعادل.",
                "لا نطلب صلاحية الموقع الجغرافي لأننا لا نمسح عن أجهزة جديدة في المحيط."
            )
        )

        InfoGuideCard(
            icon = Icons.Rounded.PhoneAndroid,
            title = "خطوات التجربة على جوالك",
            bullets = listOf(
                "1. وصّل سماعة البلوتوث بجوالك من إعدادات النظام أولاً.",
                "2. افتح تطبيق «صدى» ووافق على صلاحية البلوتوث عند طلبها.",
                "3. شغّل أي مقطع صوتي وجرّب الأوضاع (موسيقى، أفلام، مكالمات، Bass).",
                "4. فعّل «توضيح الكلام» و«محدد منع التشويه» واضغط «حفظ الإعداد».",
                "5. افصل السماعة وأعد توصيلها للتأكد من استعادة الإعدادات تلقائياً."
            )
        )
    }
}

@Composable
private fun SimpleSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(testTag))
    }
}

@Composable
private fun StatusItem(label: String, active: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (active) SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (active) "متصل" else "غير مدعوم/مقيّد",
                style = MaterialTheme.typography.bodySmall,
                color = if (active) SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InfoGuideCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    bullets: List<String>
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            bullets.forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
