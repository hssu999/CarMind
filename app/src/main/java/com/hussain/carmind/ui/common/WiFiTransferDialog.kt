package com.hussain.carmind.ui.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussain.carmind.appContainer
import com.hussain.carmind.data.transfer.WiFiTransferState
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import java.util.Locale

@Composable
fun WiFiTransferDialog(
    uiState: CarMindUiState,
    onBuildBackupJson: () -> String,
    onAction: (CarMindAction) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val server = context.applicationContext.appContainer.wifiTransferServer
    val transferState by server.state.collectAsStateWithLifecycle()

    DisposableEffect(uiState.activeVehicle.id) {
        server.start(
            vehicleName = uiState.activeVehicle.name,
            backupJsonProvider = onBuildBackupJson,
            passportHtmlProvider = {
                CarHealthPassportExporter.buildPassportHtml(
                    uiState = uiState,
                    includeBrowserPrintToolbar = true
                )
            }
        )
        onDispose {
            server.stop()
        }
    }

    RtlDialogShell(
        titleArabic = "نقل سريع للجوال عبر Wi-Fi 📡",
        onDismiss = onDismiss
    ) {
        when (val st = transferState) {
            is WiFiTransferState.Inactive -> {
                Text(
                    text = "جاري تشغيل الخادم المحلي...",
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary
                )
            }

            is WiFiTransferState.Running -> {
                val mins = st.remainingSeconds / 60
                val secs = st.remainingSeconds % 60
                val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (st.hasNetworkIp) CarColors.EmeraldContainer.copy(alpha = 0.45f) else CarColors.AmberContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, if (st.hasNetworkIp) CarColors.Emerald else CarColors.Amber)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (st.hasNetworkIp) {
                                "الخادم نشط • إغلاق أمان تلقائي خلال ${CarBidi.isolateLtr(timerText)}"
                            } else {
                                "تعذّر العثور على شبكة Wi-Fi أو Hotspot نشطة"
                            },
                            style = Typography.labelLarge,
                            color = if (st.hasNetworkIp) CarColors.Emerald else CarColors.Amber,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = CarBidi.isolateLtr(st.url),
                            style = CarTypography.NumericLarge.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = CarColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )

                        if (st.servedRequests > 0) {
                            Text(
                                text = "تم تحميل/فتح ${CarBidi.formatInt(st.servedRequests)} ملف بنجاح",
                                style = Typography.bodySmall,
                                color = CarColors.Emerald
                            )
                        }
                    }
                }

                Text(
                    text = if (st.hasNetworkIp) {
                        "1) تأكد أن شاشة السيارة والجوال على نفس شبكة Wi-Fi أو نقطة اتصال الجوال (Hotspot).\n2) افتح الرابط أعلاه في متصفح الجوال لتحميل النسخة الاحتياطية (JSON) أو حفظ «جواز صحة السيارة» كـ PDF."
                    } else {
                        "فعّل نقطة اتصال الجوال (Hotspot) وصِل شاشة السيارة بها، ثم أعد فتح هذه النافذة لظهور الرابط المحلي."
                    },
                    style = Typography.bodySmall,
                    color = CarColors.TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("CarMind Wi-Fi URL", st.url))
                            onAction(CarMindAction.ShowNotice("تم نسخ الرابط: ${st.url}"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Cyan),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                    ) {
                        Icon(CarMindIcons.Copy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("نسخ الرابط", style = Typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            server.stop("تم إيقاف خادم النقل.")
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Crimson,
                            contentColor = CarColors.TextPrimary
                        )
                    ) {
                        Icon(CarMindIcons.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إيقاف الخادم", style = Typography.labelLarge)
                    }
                }
            }

            is WiFiTransferState.Stopped -> {
                Text(
                    text = st.reasonArabic,
                    style = Typography.bodyMedium,
                    color = CarColors.Amber
                )
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.SurfaceElevated,
                        contentColor = CarColors.TextPrimary
                    )
                ) {
                    Text("إغلاق", style = Typography.labelLarge)
                }
            }

            is WiFiTransferState.Error -> {
                Text(
                    text = st.messageArabic,
                    style = Typography.bodyMedium,
                    color = CarColors.Crimson
                )
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Crimson,
                        contentColor = CarColors.TextPrimary
                    )
                ) {
                    Text("إغلاق", style = Typography.labelLarge)
                }
            }
        }
    }
}
